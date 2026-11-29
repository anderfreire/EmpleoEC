package com.example.data.network

import com.example.core.Brand
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import javax.net.ssl.SSLException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SearchCookieJar

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SearchHttpClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SearchNoRedirectHttpClient

data class HttpResponseData(
    val statusCode: Int,
    val body: String,
    val location: String? = null,
    val finalUrl: String = "",
    val contentType: String = "",
    val bytes: ByteArray? = null
)

class PortalHttpException(
    val statusCode: Int,
    message: String
) : Exception(message)

/**
 * Cancellation-safe replacement for Kotlin's [runCatching] inside suspend functions.
 * Always rethrows [CancellationException] so cancelled UI jobs release Mutex locks immediately
 * instead of triggering phantom retries or emitting fake error states.
 */
suspend inline fun <T> runCatchingNonCancellation(block: suspend () -> T): Result<T> {
    return try {
        Result.success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        Result.failure(t)
    }
}

object PortalErrorFormatter {
    fun friendlyMessage(
        err: Throwable,
        fallback: String = "No se pudo conectar con el portal oficial de empleo."
    ): String {
        return when (err) {
            is PortalHttpException -> when {
                err.statusCode >= 500 ->
                    "El portal oficial presentó una interrupción (${err.statusCode}). Intenta nuevamente."
                err.message?.isNotBlank() == true -> err.message!!
                else -> fallback
            }

            is SocketTimeoutException, is InterruptedIOException ->
                "El portal oficial tardó demasiado en responder. Toca Reintentar."

            is UnknownHostException ->
                "Sin conexión a internet o no se pudo resolver el portal oficial."

            is ConnectException ->
                "No se pudo establecer conexión con el portal oficial. Intenta nuevamente."

            is SSLException ->
                "Error de conexión segura con el portal oficial. Verifica tu red e intenta nuevamente."

            is IOException ->
                "La conexión con el portal se interrumpió. Intenta nuevamente."

            else -> {
                val raw = err.message.orEmpty()
                when {
                    raw.contains("timeout", ignoreCase = true) ||
                        raw.contains("timed out", ignoreCase = true) ->
                        "El portal oficial tardó demasiado en responder. Toca Reintentar."
                    raw.isNotBlank() -> raw
                    else -> fallback
                }
            }
        }
    }
}

@Singleton
class PortalNetworkClient @Inject constructor(
    @SearchCookieJar val searchCookies: IsolatedCookieJar,
    @SearchHttpClient private val searchClient: OkHttpClient,
    @SearchNoRedirectHttpClient private val searchNoRedirectClient: OkHttpClient
) {
    inner class IsolatedPortalSession internal constructor(
        private val isolatedCookies: IsolatedCookieJar,
        private val isolatedClient: OkHttpClient,
        private val isolatedNoRedirectClient: OkHttpClient
    ) {
        suspend fun get(
            pathOrUrl: String,
            followRedirects: Boolean = true
        ): HttpResponseData = executeGet(
            client = if (followRedirects) isolatedClient else isolatedNoRedirectClient,
            pathOrUrl = pathOrUrl,
            cookieJar = isolatedCookies
        )

        suspend fun postAjax(
            pathOrUrl: String,
            fields: List<Pair<String, String>>
        ): HttpResponseData = executePost(
            client = isolatedClient,
            pathOrUrl = pathOrUrl,
            fields = fields,
            isAjax = true,
            cookieJar = isolatedCookies
        )

        suspend fun postClassic(
            pathOrUrl: String,
            fields: List<Pair<String, String>>,
            followRedirects: Boolean = false
        ): HttpResponseData = executePost(
            client = if (followRedirects) isolatedClient else isolatedNoRedirectClient,
            pathOrUrl = pathOrUrl,
            fields = fields,
            isAjax = false,
            cookieJar = isolatedCookies
        )

        fun clearCookies() {
            isolatedCookies.clear()
        }
    }

    /**
     * Evicts all idle TCP sockets from the shared connection pool so stale half-open sockets
     * (after Doze, carrier NAT drops, or NetScaler resets) are never reused.
     */
    fun evictIdleConnections() {
        searchClient.connectionPool.evictAll()
    }

    /**
     * Creates a lightweight ephemeral HTTP/JSF session with its own clean CookieJar while
     * reusing the shared OkHttp connection pool. Used by alert checks and exact offer-code
     * resolution so they never pollute or race with the foreground Empleos JSF session.
     */
    fun createIsolatedSearchSession(): IsolatedPortalSession {
        val jar = IsolatedCookieJar()
        val client = searchClient.newBuilder().cookieJar(jar).build()
        val noRedirectClient = searchNoRedirectClient.newBuilder().cookieJar(jar).build()
        return IsolatedPortalSession(jar, client, noRedirectClient)
    }

    suspend fun getSearch(
        pathOrUrl: String,
        followRedirects: Boolean = true
    ): HttpResponseData = executeGet(
        client = if (followRedirects) searchClient else searchNoRedirectClient,
        pathOrUrl = pathOrUrl,
        cookieJar = searchCookies
    )

    suspend fun postSearchAjax(
        pathOrUrl: String,
        fields: List<Pair<String, String>>
    ): HttpResponseData = executePost(
        client = searchClient,
        pathOrUrl = pathOrUrl,
        fields = fields,
        isAjax = true,
        cookieJar = searchCookies
    )

    suspend fun postSearchClassic(
        pathOrUrl: String,
        fields: List<Pair<String, String>>,
        followRedirects: Boolean = false,
        expectBinary: Boolean = false
    ): HttpResponseData = executePost(
        client = if (followRedirects) searchClient else searchNoRedirectClient,
        pathOrUrl = pathOrUrl,
        fields = fields,
        isAjax = false,
        expectBinary = expectBinary,
        cookieJar = searchCookies
    )

    private fun resolveUrl(pathOrUrl: String): String {
        return when {
            pathOrUrl.startsWith("http://") || pathOrUrl.startsWith("https://") -> pathOrUrl
            pathOrUrl.startsWith("/socioEmpleo-war") -> "https://encuentraempleo.trabajo.gob.ec$pathOrUrl"
            pathOrUrl.startsWith("/") -> "${Brand.BASE_URL}$pathOrUrl"
            else -> "${Brand.BASE_URL}/$pathOrUrl"
        }
    }

    private suspend fun executeGet(
        client: OkHttpClient,
        pathOrUrl: String,
        cookieJar: IsolatedCookieJar
    ): HttpResponseData {
        val url = resolveUrl(pathOrUrl)
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", Brand.USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "es-EC,es;q=0.9,en;q=0.8")
            .get()
            .build()
        return awaitCall(client, req, expectBinary = false, cookieJar = cookieJar)
    }

    private suspend fun executePost(
        client: OkHttpClient,
        pathOrUrl: String,
        fields: List<Pair<String, String>>,
        isAjax: Boolean,
        expectBinary: Boolean = false,
        cookieJar: IsolatedCookieJar
    ): HttpResponseData {
        val url = resolveUrl(pathOrUrl)
        val formBuilder = FormBody.Builder(Charsets.UTF_8)
        fields.forEach { (k, v) -> formBuilder.add(k, v) }

        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", Brand.USER_AGENT)
            .header("Accept-Language", "es-EC,es;q=0.9,en;q=0.8")
            .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            .post(formBuilder.build())

        if (isAjax) {
            builder
                .header("Faces-Request", "partial/ajax")
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Accept", "application/xml, text/xml, */*; q=0.01")
        } else {
            builder.header("Accept", "text/html,application/xhtml+xml,application/xml,application/pdf;q=0.9,*/*;q=0.8")
        }

        return awaitCall(client, builder.build(), expectBinary = expectBinary, cookieJar = cookieJar)
    }

    /**
     * Executes an OkHttp [Call] asynchronously with immediate coroutine cancellation support.
     * Cancelling the calling coroutine aborts the underlying socket immediately instead of
     * keeping Mutex locks stuck until readTimeout expires.
     */
    private suspend fun awaitCall(
        client: OkHttpClient,
        request: Request,
        expectBinary: Boolean,
        cookieJar: IsolatedCookieJar
    ): HttpResponseData = suspendCancellableCoroutine { cont ->
        val call = client.newCall(request)
        cont.invokeOnCancellation {
            call.cancel()
        }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (call.isCanceled() || !cont.isActive) return
                client.connectionPool.evictAll()
                cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (call.isCanceled() || !cont.isActive) return
                    try {
                        val rawBytes = resp.body?.bytes()
                        val contentType = resp.header("Content-Type").orEmpty()
                        val text = if (expectBinary && contentType.contains("pdf", ignoreCase = true)) {
                            ""
                        } else {
                            rawBytes?.toString(Charsets.UTF_8).orEmpty()
                        }
                        cookieJar.markActivity()
                        if (cont.isActive) {
                            cont.resume(
                                HttpResponseData(
                                    statusCode = resp.code,
                                    body = text,
                                    location = resp.header("Location"),
                                    finalUrl = resp.request.url.toString(),
                                    contentType = contentType,
                                    bytes = rawBytes
                                )
                            )
                        }
                    } catch (e: IOException) {
                        if (call.isCanceled() || !cont.isActive) return
                        client.connectionPool.evictAll()
                        cont.resumeWithException(e)
                    } catch (t: Throwable) {
                        if (cont.isActive) {
                            cont.resumeWithException(t)
                        }
                    }
                }
            }
        })
    }
}
