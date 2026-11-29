package com.example

import com.example.core.Brand
import com.example.data.local.CacheDao
import com.example.data.local.CacheEntryEntity
import com.example.data.local.CodeMapDao
import com.example.data.local.CodeMapEntity
import com.example.data.local.RecentSearchEntity
import com.example.data.local.RecentSearchesDao
import com.example.data.local.SavedOfferEntity
import com.example.data.local.SavedOffersDao
import com.example.data.network.IsolatedCookieJar
import com.example.data.network.PortalErrorFormatter
import com.example.data.network.PortalHttpException
import com.example.data.network.PortalNetworkClient
import com.example.data.network.runCatchingNonCancellation
import com.example.data.repository.JobsRepositoryImpl
import com.example.domain.model.OfferDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class NetworkResilienceTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    @Test
    fun `cookie jar marks session stale after idle TTL or expired NetScaler stickiness cookie`() {
        val now = AtomicLong(1_000_000L)
        val jar = IsolatedCookieJar(clock = now::get)
        val url = "https://encuentraempleo.trabajo.gob.ec/socioEmpleo-war/paginas/procesos/busquedaOferta.jsf".toHttpUrl()

        assertTrue("Empty jar must be stale", jar.isSessionStale(Brand.PORTAL_SESSION_TTL_MS))

        val jsession = Cookie.Builder()
            .name("JSESSIONID")
            .value("abc123")
            .domain("encuentraempleo.trabajo.gob.ec")
            .path("/socioEmpleo-war")
            .secure()
            .httpOnly()
            .build()
        val netScaler = Cookie.Builder()
            .name("NSC_JOmnkwatc53jecrcfmkoaierrq1sab2")
            .value("sticky-node-1")
            .domain("encuentraempleo.trabajo.gob.ec")
            .path("/")
            .expiresAt(now.get() + 30 * 60_000L)
            .secure()
            .httpOnly()
            .build()

        jar.saveFromResponse(url, listOf(jsession, netScaler))
        assertFalse("Fresh session with JSESSIONID + NSC_* must not be stale", jar.isSessionStale(Brand.PORTAL_SESSION_TTL_MS))

        // Advance 21 minutes without activity -> exceeds 20-min portal session TTL
        now.addAndGet(21 * 60_000L)
        assertTrue("Session idle > 20 min must be marked stale", jar.isSessionStale(Brand.PORTAL_SESSION_TTL_MS))

        // Even if activity is marked at 31 min, NSC_* has expired while JSESSIONID remains -> still stale!
        now.addAndGet(10 * 60_000L)
        jar.markActivity()
        assertFalse("JSESSIONID still exists in jar", jar.isEmpty())
        assertTrue("Orphaned JSESSIONID without NSC_* must be marked stale", jar.isSessionStale(Brand.PORTAL_SESSION_TTL_MS))

        jar.clear()
        assertTrue("Cleared jar must be empty", jar.isEmpty())
    }

    @Test
    fun `runCatchingNonCancellation rethrows CancellationException and wraps IOException`() = runBlocking {
        try {
            runCatchingNonCancellation<Unit> {
                throw CancellationException("user cancelled")
            }
            fail("CancellationException must never be swallowed")
        } catch (_: CancellationException) {
            // Expected
        }

        val ioResult = runCatchingNonCancellation<String> {
            throw SocketTimeoutException("timeout")
        }
        assertTrue(ioResult.isFailure)
        assertTrue(ioResult.exceptionOrNull() is SocketTimeoutException)
    }

    @Test
    fun `error formatter translates socket and HTTP failures into friendly Spanish messages`() {
        assertTrue(
            PortalErrorFormatter.friendlyMessage(SocketTimeoutException("timeout"))
                .contains("tardó demasiado", ignoreCase = true)
        )
        assertTrue(
            PortalErrorFormatter.friendlyMessage(UnknownHostException("host"))
                .contains("Sin conexión", ignoreCase = true)
        )
        assertTrue(
            PortalErrorFormatter.friendlyMessage(ConnectException("refused"))
                .contains("establecer conexión", ignoreCase = true)
        )
        assertTrue(
            PortalErrorFormatter.friendlyMessage(PortalHttpException(503, "Service Unavailable"))
                .contains("503")
        )
        assertTrue(
            PortalErrorFormatter.friendlyMessage(IOException("broken pipe"))
                .contains("interrumpió", ignoreCase = true)
        )
    }

    @Test
    fun `cancelling coroutine aborts hanging OkHttp call immediately instead of waiting for readTimeout`() = runBlocking {
        ServerSocket(0).use { serverSocket ->
            val port = serverSocket.localPort
            val acceptThread = Thread {
                runCatching {
                    val clientSocket = serverSocket.accept()
                    Thread.sleep(10_000)
                    clientSocket.close()
                }
            }.apply { isDaemon = true; start() }

            val jar = IsolatedCookieJar()
            val client = OkHttpClient.Builder()
                .connectionPool(ConnectionPool(2, 30, TimeUnit.SECONDS))
                .protocols(listOf(Protocol.HTTP_1_1))
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .callTimeout(20, TimeUnit.SECONDS)
                .cookieJar(jar)
                .build()
            val network = PortalNetworkClient(
                searchCookies = jar,
                searchClient = client,
                searchNoRedirectClient = client
            )

            val startMs = System.currentTimeMillis()
            val job = launch(Dispatchers.IO) {
                network.getSearch("http://127.0.0.1:$port/hang")
            }
            delay(150)
            job.cancel()
            job.join()
            val elapsedMs = System.currentTimeMillis() - startMs

            assertTrue(
                "Cancelled HTTP call must terminate immediately (elapsed=${elapsedMs}ms)",
                elapsedMs < 2_000L
            )
            acceptThread.interrupt()
        }
    }

    @Test
    fun `concurrent getCatalogs calls deduplicate into a single portal GET and fresh cached offer detail makes zero extra network calls`() = runBlocking {
        val requestCount = AtomicInteger(0)
        val fakeCatalogHtml = """
            <html><body>
            <form id="formBuscaOferta">
              <input type="hidden" name="javax.faces.ViewState" value="vs-test-123" />
              <select id="formBuscaOferta:provincia_input">
                <option value="-1">Todas</option>
                <option value="17">PICHINCHA</option>
              </select>
              <select id="formBuscaOferta:areaLaboral_input">
                <option value="-1">Todas</option>
              </select>
              <select id="formBuscaOferta:remuneracion_input">
                <option value="-1">Todos</option>
              </select>
            </form>
            </body></html>
        """.trimIndent()

        val interceptor = Interceptor { chain ->
            requestCount.incrementAndGet()
            Thread.sleep(80)
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .addHeader("Set-Cookie", "JSESSIONID=test-session-1; Path=/socioEmpleo-war")
                .body(fakeCatalogHtml.toResponseBody("text/html; charset=utf-8".toMediaType()))
                .build()
        }

        val searchJar = IsolatedCookieJar()
        val client = OkHttpClient.Builder()
            .cookieJar(searchJar)
            .addInterceptor(interceptor)
            .build()
        val network = PortalNetworkClient(
            searchCookies = searchJar,
            searchClient = client,
            searchNoRedirectClient = client
        )

        val cacheDao = InMemoryCacheDao()
        val codeMapDao = InMemoryCodeMapDao()
        val repo = JobsRepositoryImpl(
            network = network,
            cacheDao = cacheDao,
            codeMapDao = codeMapDao,
            savedOffersDao = InMemorySavedOffersDao(),
            recentSearchesDao = InMemoryRecentSearchesDao(),
            json = json
        )

        // Simulate JobsViewModel + AlertsViewModel calling getCatalogs() simultaneously on cold start
        val results = listOf(
            async(Dispatchers.IO) { repo.getCatalogs() },
            async(Dispatchers.IO) { repo.getCatalogs() }
        ).awaitAll()

        assertTrue(results.all { it.isSuccess })
        assertEquals("Concurrent startup getCatalogs() must issue only 1 GET", 1, requestCount.get())

        // Seed a fresh OfferDetail cache entry with an expired end date and verify 0 extra HTTP calls
        val cachedDetail = OfferDetail(
            idOfeLab = "999001",
            code = "OFERTA-0001",
            fields = mapOf("Fecha finalización" to "01/01/2020"),
            active = true,
            expired = false
        )
        cacheDao.put(
            CacheEntryEntity(
                key = "detail:v2:999001",
                payloadJson = json.encodeToString(cachedDetail),
                updatedAtMillis = System.currentTimeMillis()
            )
        )

        val detailResult = repo.getOfferDetailById("999001")
        assertTrue(detailResult.isSuccess)
        val cached = detailResult.getOrNull()
        assertNotNull(cached)
        assertTrue("Locally expired offer date must be detected offline", cached!!.expired)
        assertFalse(cached.active)
        assertEquals("Fresh cached OfferDetail must make 0 extra network requests", 1, requestCount.get())
    }

    private class InMemoryCacheDao : CacheDao {
        private val map = LinkedHashMap<String, CacheEntryEntity>()
        override suspend fun getByKey(key: String): CacheEntryEntity? = synchronized(map) { map[key] }
        override suspend fun put(entry: CacheEntryEntity) = synchronized(map) { map[entry.key] = entry }
        override suspend fun clearAll() = synchronized(map) { map.clear() }
    }

    private class InMemoryCodeMapDao : CodeMapDao {
        private val map = LinkedHashMap<String, String>()
        override suspend fun getIdByCode(offerCode: String): String? = synchronized(map) { map[offerCode] }
        override suspend fun put(entry: CodeMapEntity) { synchronized(map) { map[entry.offerCode] = entry.idOfeLab } }
    }

    private class InMemorySavedOffersDao : SavedOffersDao {
        private val flow = MutableStateFlow<List<SavedOfferEntity>>(emptyList())
        override fun observeAll(): Flow<List<SavedOfferEntity>> = flow
        override suspend fun getByKey(key: String): SavedOfferEntity? = flow.value.firstOrNull { it.codeOrKey == key }
        override suspend fun insert(entity: SavedOfferEntity) { flow.value = flow.value + entity }
        override suspend fun deleteByKey(key: String) { flow.value = flow.value.filterNot { it.codeOrKey == key } }
    }

    private class InMemoryRecentSearchesDao : RecentSearchesDao {
        private val flow = MutableStateFlow<List<String>>(emptyList())
        override fun observeRecent(): Flow<List<String>> = flow
        override suspend fun upsert(entity: RecentSearchEntity) { flow.value = (listOf(entity.query) + flow.value).distinct() }
        override suspend fun trimToMax() {}
        override suspend fun clearAll() { flow.value = emptyList() }
    }
}
