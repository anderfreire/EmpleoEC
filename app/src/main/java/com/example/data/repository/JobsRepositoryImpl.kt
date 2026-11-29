package com.example.data.repository

import com.example.core.Brand
import com.example.core.PortalDateUtils
import com.example.core.PortalTextFormatter
import com.example.data.local.CacheDao
import com.example.data.local.CacheEntryEntity
import com.example.data.local.CodeMapDao
import com.example.data.local.CodeMapEntity
import com.example.data.local.RecentSearchEntity
import com.example.data.local.RecentSearchesDao
import com.example.data.local.SavedOfferEntity
import com.example.data.local.SavedOffersDao
import com.example.data.network.PortalErrorFormatter
import com.example.data.network.PortalHttpException
import com.example.data.network.PortalNetworkClient
import com.example.data.network.runCatchingNonCancellation
import com.example.data.parser.JsfParser
import com.example.domain.model.OfferDetail
import com.example.domain.model.OfferSummary
import com.example.domain.model.PublicInstitutionsPageResult
import com.example.domain.model.PublicVacanciesPageResult
import com.example.domain.model.SearchCatalogs
import com.example.domain.model.SearchFilters
import com.example.domain.model.SearchPageResult
import com.example.domain.model.SelectOption
import com.example.domain.model.SwrState
import com.example.domain.repository.JobsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JobsRepositoryImpl @Inject constructor(
    private val network: PortalNetworkClient,
    private val cacheDao: CacheDao,
    private val codeMapDao: CodeMapDao,
    private val savedOffersDao: SavedOffersDao,
    private val recentSearchesDao: RecentSearchesDao,
    private val json: Json
) : JobsRepository {

    private val searchMutex = Mutex()
    private val publicMutex = Mutex()

    private var viewState: String = ""
    private var privateSessionInitializedAt: Long = 0L
    private var searchButtonId: String = "formBuscaOferta:j_idt45"
    private var nextPageButtonId: String = "formBuscaOferta:j_idt77"
    private var lastSearchFilters: String? = null
    private var lastSearchFiltersObj: SearchFilters = SearchFilters()
    private var lastSearchPage: Int = 1
    private var lastSearchTotalRecords: Int = -1
    private var lastSessionOffers: List<OfferSummary> = emptyList()
    private var activeProvince: String = "-1"

    private var publicViewState: String = ""
    private var publicSessionInitializedAt: Long = 0L
    private var publicTotalPages: Int = 1
    private var publicVacancyModalPage: Int = 1

    override val savedOffers: Flow<List<OfferSummary>> = savedOffersDao.observeAll().map { entities ->
        entities.mapNotNull { entity ->
            runCatching {
                val decoded = json.decodeFromString<OfferSummary>(entity.offerJson)
                com.example.core.PortalTextFormatter.sanitizeLegacyOffer(decoded)
            }.getOrNull()
        }
    }

    override val recentSearches: Flow<List<String>> = recentSearchesDao.observeRecent()

    private fun isPrivateSessionStale(now: Long = System.currentTimeMillis()): Boolean {
        return viewState.isBlank() ||
            network.searchCookies.isSessionStale(Brand.PORTAL_SESSION_TTL_MS) ||
            (now - privateSessionInitializedAt > Brand.PORTAL_SESSION_TTL_MS)
    }

    private fun isPublicSessionStale(now: Long = System.currentTimeMillis()): Boolean {
        return publicViewState.isBlank() ||
            network.searchCookies.isSessionStale(Brand.PORTAL_SESSION_TTL_MS) ||
            (now - publicSessionInitializedAt > Brand.PORTAL_SESSION_TTL_MS)
    }

    override suspend fun getCatalogs(forceRefresh: Boolean): Result<SearchCatalogs> = runCatchingNonCancellation {
        if (!forceRefresh) {
            val cached = cacheDao.getByKey("catalogs")
            if (cached != null && System.currentTimeMillis() - cached.updatedAtMillis < Brand.CATALOG_CACHE_MS) {
                return@runCatchingNonCancellation json.decodeFromString<SearchCatalogs>(cached.payloadJson)
            }
        }
        searchMutex.withLock {
            // Double-check inside lock so concurrent startup callers (Jobs + Alerts) never fire duplicate GETs
            if (!forceRefresh) {
                val cachedInside = cacheDao.getByKey("catalogs")
                if (cachedInside != null && System.currentTimeMillis() - cachedInside.updatedAtMillis < Brand.CATALOG_CACHE_MS) {
                    return@runCatchingNonCancellation json.decodeFromString<SearchCatalogs>(cachedInside.payloadJson)
                }
            }
            val html = initSessionLocked(clearCookies = isPrivateSessionStale())
            val catalogs = JsfParser.parseSearchCatalogs(html)
            cacheDao.put(
                CacheEntryEntity(
                    key = "catalogs",
                    payloadJson = json.encodeToString(catalogs),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            catalogs
        }
    }

    override suspend fun getCitiesByProvince(provinceId: String): Result<List<SelectOption>> = runCatchingNonCancellation {
        if (provinceId == "-1") return@runCatchingNonCancellation listOf(SelectOption("-1", "Todas"))
        val cacheKey = "cities:$provinceId"
        val cached = cacheDao.getByKey(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.updatedAtMillis < Brand.CATALOG_CACHE_MS) {
            val parsedCached = runCatching { json.decodeFromString<List<SelectOption>>(cached.payloadJson) }.getOrNull()
            if (!parsedCached.isNullOrEmpty()) {
                return@runCatchingNonCancellation parsedCached
            }
        }
        searchMutex.withLock {
            val cachedInside = cacheDao.getByKey(cacheKey)
            if (cachedInside != null && System.currentTimeMillis() - cachedInside.updatedAtMillis < Brand.CATALOG_CACHE_MS) {
                val parsedCached = runCatching { json.decodeFromString<List<SelectOption>>(cachedInside.payloadJson) }.getOrNull()
                if (!parsedCached.isNullOrEmpty()) {
                    return@runCatchingNonCancellation parsedCached
                }
            }
            if (isPrivateSessionStale()) {
                initSessionLocked(clearCookies = true)
            }
            val cities = try {
                fetchCitiesLocked(provinceId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                initSessionLocked(clearCookies = true)
                fetchCitiesLocked(provinceId)
            }
            if (cities.isNotEmpty()) {
                cacheDao.put(
                    CacheEntryEntity(
                        key = cacheKey,
                        payloadJson = json.encodeToString(cities),
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
                return@runCatchingNonCancellation cities
            }
            if (cached != null) {
                val staleCached = runCatching { json.decodeFromString<List<SelectOption>>(cached.payloadJson) }.getOrNull()
                if (!staleCached.isNullOrEmpty()) return@runCatchingNonCancellation staleCached
            }
            emptyList()
        }
    }

    override fun searchPrivateOffersSwr(
        filters: SearchFilters,
        forceRefresh: Boolean
    ): Flow<SwrState<SearchPageResult>> = flow {
        val cacheKey = "offers:v2:${json.encodeToString(filters)}"
        val cachedEntry = if (!forceRefresh) cacheDao.getByKey(cacheKey) else null
        val cachedValue = cachedEntry?.let {
            runCatching { json.decodeFromString<SearchPageResult>(it.payloadJson) }.getOrNull()
        }
        val age = if (cachedEntry != null) System.currentTimeMillis() - cachedEntry.updatedAtMillis else Long.MAX_VALUE

        if (cachedValue != null && age < Brand.FRESH_SEARCH_CACHE_MS) {
            emit(SwrState.Data(cachedValue, isRevalidating = false, fromCache = true))
            return@flow
        }

        // If any cached page exists (even older than 10 min after returning hours later),
        // show it immediately while revalidating in the background so transient portal slowness
        // never leaves the user staring at a blank timeout screen.
        if (cachedValue != null) {
            emit(SwrState.Data(cachedValue, isRevalidating = true, fromCache = true))
            val freshResult = searchPrivateOffersDirect(filters)
            freshResult.onSuccess { fresh ->
                cacheDao.put(
                    CacheEntryEntity(
                        key = cacheKey,
                        payloadJson = json.encodeToString(fresh),
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
                emit(SwrState.Data(fresh, isRevalidating = false, fromCache = false))
            }.onFailure {
                emit(SwrState.Data(cachedValue, isRevalidating = false, fromCache = true))
            }
            return@flow
        }

        emit(SwrState.Loading)
        val liveResult = searchPrivateOffersDirect(filters)
        liveResult.onSuccess { fresh ->
            cacheDao.put(
                CacheEntryEntity(
                    key = cacheKey,
                    payloadJson = json.encodeToString(fresh),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            emit(SwrState.Data(fresh, isRevalidating = false, fromCache = false))
        }.onFailure { err ->
            emit(
                SwrState.Error(
                    message = friendlyErrorMessage(err),
                    isNetworkError = true
                )
            )
        }
    }

    override suspend fun searchPrivateOffersDirect(filters: SearchFilters): Result<SearchPageResult> =
        runCatchingNonCancellation {
            val fresh = searchMutex.withLock {
                executePrivateSearchWithRetryLocked(filters)
            }
            if (filters.pagina == 1) {
                val cacheKey = "offers:v2:${json.encodeToString(filters)}"
                cacheDao.put(
                    CacheEntryEntity(
                        key = cacheKey,
                        payloadJson = json.encodeToString(fresh),
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
            fresh
        }

    override suspend fun searchPrivateOffersIsolated(
        filters: SearchFilters,
        maxPages: Int
    ): Result<SearchPageResult> = runCatchingNonCancellation {
        val cleanFilters = filters.copy(pagina = 1)
        val clampedMaxPages = maxPages.coerceIn(1, 5)
        try {
            executeIsolatedPrivateSearch(cleanFilters, clampedMaxPages)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            network.evictIdleConnections()
            executeIsolatedPrivateSearch(cleanFilters, clampedMaxPages)
        }
    }

    private suspend fun executeIsolatedPrivateSearch(
        filters: SearchFilters,
        maxPages: Int
    ): SearchPageResult {
        val session = network.createIsolatedSearchSession()
        var initResp = session.get("/paginas/procesos/busquedaOferta.jsf")
        if (initResp.statusCode >= 500) {
            session.clearCookies()
            initResp = session.get("/paginas/procesos/busquedaOferta.jsf")
        }
        if (initResp.statusCode >= 500) {
            throw PortalHttpException(initResp.statusCode, "El portal oficial respondió con error ${initResp.statusCode}")
        }
        var isoViewState = JsfParser.extractHtmlViewState(initResp.body)
            ?: throw IllegalStateException("No se pudo iniciar la sesión aislada del portal")
        val isoSearchBtn = JsfParser.extractPrivateSearchButtonId(initResp.body)
        val isoNextBtn = JsfParser.extractPrivateNextPageButtonId(initResp.body)

        // Sync province SelectOneMenu on server so ciudad SelectItems are valid for JSF validation
        if (filters.provincia != "-1") {
            val provResp = session.postAjax(
                "/paginas/procesos/busquedaOferta.jsf",
                listOf(
                    "javax.faces.partial.ajax" to "true",
                    "javax.faces.source" to "formBuscaOferta:provincia",
                    "javax.faces.partial.execute" to "formBuscaOferta",
                    "javax.faces.partial.render" to "formBuscaOferta:filtrosBusca",
                    "javax.faces.behavior.event" to "valueChange",
                    "javax.faces.partial.event" to "change",
                    "formBuscaOferta" to "formBuscaOferta",
                    "formBuscaOferta:provincia_input" to filters.provincia,
                    "formBuscaOferta:ciudad_input" to "-1",
                    "formBuscaOferta:areaLaboral_input" to "-1",
                    "formBuscaOferta:remuneracion_input" to "-1",
                    "javax.faces.ViewState" to isoViewState
                )
            )
            if (provResp.statusCode >= 500 || JsfParser.hasPrivateSearchValidationError(provResp.body)) {
                throw PortalHttpException(provResp.statusCode, "Error al seleccionar provincia en el portal")
            }
            JsfParser.extractXmlViewState(provResp.body)?.let { isoViewState = it }
        }

        val searchFields = mutableListOf(
            "javax.faces.partial.ajax" to "true",
            "javax.faces.source" to isoSearchBtn,
            "javax.faces.partial.execute" to "@all",
            "javax.faces.partial.render" to "formBuscaOferta formBuscaOferta:msg",
            isoSearchBtn to isoSearchBtn,
            "formBuscaOferta" to "formBuscaOferta",
            "formBuscaOferta:ofertaNumero" to filters.ofertaNumero,
            "formBuscaOferta:vacante" to filters.vacante,
            "formBuscaOferta:fechaDesdeCal_input" to "",
            "formBuscaOferta:fechaHastaCal_input" to "",
            "formBuscaOferta:provincia_input" to filters.provincia,
            "formBuscaOferta:ciudad_input" to filters.ciudad,
            "formBuscaOferta:areaLaboral_input" to filters.area,
            "formBuscaOferta:remuneracion_input" to filters.remuneracion,
            "formBuscaOferta:conocimientosCargo" to "",
            "formBuscaOferta:empleoVerdeId" to ""
        )
        if (initResp.body.contains("formBuscaOferta:pagina_input")) {
            searchFields += "formBuscaOferta:pagina_input" to "1"
        }
        searchFields += "javax.faces.ViewState" to isoViewState

        val searchResp = session.postAjax("/paginas/procesos/busquedaOferta.jsf", searchFields)
        if (searchResp.statusCode >= 500 ||
            !searchResp.body.contains("formBuscaOferta") ||
            JsfParser.hasPrivateSearchValidationError(searchResp.body)
        ) {
            throw PortalHttpException(searchResp.statusCode, "El portal rechazó la consulta de alerta")
        }
        JsfParser.extractXmlViewState(searchResp.body)?.let { isoViewState = it }
        val cdata1 = JsfParser.extractCdata(searchResp.body, "formBuscaOferta") ?: searchResp.body
        if (!JsfParser.verifyPrivateSearchFiltersApplied(cdata1, filters)) {
            throw IllegalStateException("El portal devolvió resultados sin aplicar los filtros de la alerta")
        }

        val page1 = JsfParser.parsePrivateSearchResult(cdata1)
        if (maxPages <= 1 || page1.totalPages <= 1 || page1.offers.isEmpty()) {
            return page1
        }

        val combined = mutableListOf<OfferSummary>()
        val seenKeys = hashSetOf<String>()
        fun appendUnique(list: List<OfferSummary>) {
            for (offer in list) {
                val key = offer.code.ifBlank { "${offer.company}:${offer.title}:${offer.sourcePage}:${offer.index}" }
                if (seenKeys.add(key)) combined += offer
            }
        }
        appendUnique(page1.offers)

        val targetLimit = minOf(maxPages, page1.totalPages)
        var lastFetchedPage = 1
        for (targetPage in 2..targetLimit) {
            val pageResp = session.postAjax(
                "/paginas/procesos/busquedaOferta.jsf",
                listOf(
                    "javax.faces.partial.ajax" to "true",
                    "javax.faces.source" to "formBuscaOferta:pagina",
                    "javax.faces.partial.execute" to "formBuscaOferta:pagina",
                    "javax.faces.partial.render" to "formBuscaOferta",
                    "javax.faces.behavior.event" to "valueChange",
                    "javax.faces.partial.event" to "change",
                    "formBuscaOferta" to "formBuscaOferta",
                    "formBuscaOferta:pagina_input" to targetPage.toString(),
                    "javax.faces.ViewState" to isoViewState
                )
            )
            if (pageResp.statusCode >= 500 ||
                !pageResp.body.contains("formBuscaOferta") ||
                JsfParser.hasPrivateSearchValidationError(pageResp.body)
            ) {
                break
            }
            JsfParser.extractXmlViewState(pageResp.body)?.let { isoViewState = it }
            val pageCdata = JsfParser.extractCdata(pageResp.body, "formBuscaOferta") ?: pageResp.body
            var parsedPage = JsfParser.parsePrivateSearchResult(pageCdata)

            // Fallback to Next button if SelectOneMenu valueChange didn't advance
            if (parsedPage.currentPage != targetPage) {
                val nextResp = session.postAjax(
                    "/paginas/procesos/busquedaOferta.jsf",
                    listOf(
                        "javax.faces.partial.ajax" to "true",
                        "javax.faces.source" to isoNextBtn,
                        "javax.faces.partial.execute" to "@all",
                        "javax.faces.partial.render" to "formBuscaOferta",
                        isoNextBtn to isoNextBtn,
                        "formBuscaOferta" to "formBuscaOferta",
                        "formBuscaOferta:ofertaNumero" to filters.ofertaNumero,
                        "formBuscaOferta:vacante" to filters.vacante,
                        "formBuscaOferta:fechaDesdeCal_input" to "",
                        "formBuscaOferta:fechaHastaCal_input" to "",
                        "formBuscaOferta:provincia_input" to filters.provincia,
                        "formBuscaOferta:ciudad_input" to filters.ciudad,
                        "formBuscaOferta:areaLaboral_input" to filters.area,
                        "formBuscaOferta:remuneracion_input" to filters.remuneracion,
                        "formBuscaOferta:conocimientosCargo" to "",
                        "formBuscaOferta:empleoVerdeId" to "",
                        "formBuscaOferta:pagina_input" to targetPage.toString(),
                        "javax.faces.ViewState" to isoViewState
                    )
                )
                if (nextResp.statusCode >= 500 || JsfParser.hasPrivateSearchValidationError(nextResp.body)) {
                    break
                }
                JsfParser.extractXmlViewState(nextResp.body)?.let { isoViewState = it }
                val nextCdata = JsfParser.extractCdata(nextResp.body, "formBuscaOferta") ?: nextResp.body
                parsedPage = JsfParser.parsePrivateSearchResult(nextCdata)
            }

            if (parsedPage.offers.isEmpty()) break
            appendUnique(parsedPage.offers)
            lastFetchedPage = parsedPage.currentPage.coerceAtLeast(targetPage)
        }

        return SearchPageResult(
            offers = combined,
            totalRecords = page1.totalRecords.coerceAtLeast(combined.size),
            currentPage = lastFetchedPage,
            totalPages = page1.totalPages
        )
    }

    private suspend fun initSessionLocked(clearCookies: Boolean = false): String {
        if (clearCookies) {
            network.searchCookies.clear()
            network.evictIdleConnections()
            publicViewState = ""
            publicSessionInitializedAt = 0L
        }
        var resp = network.getSearch("/paginas/procesos/busquedaOferta.jsf")
        if (resp.statusCode >= 500) {
            network.searchCookies.clear()
            network.evictIdleConnections()
            publicViewState = ""
            publicSessionInitializedAt = 0L
            resp = network.getSearch("/paginas/procesos/busquedaOferta.jsf")
        }
        if (resp.statusCode >= 500) {
            throw PortalHttpException(resp.statusCode, "El portal oficial respondió con error ${resp.statusCode}")
        }
        val vs = JsfParser.extractHtmlViewState(resp.body)
            ?: throw IllegalStateException("No se pudo obtener el estado de sesión del portal")
        viewState = vs
        privateSessionInitializedAt = System.currentTimeMillis()
        searchButtonId = JsfParser.extractPrivateSearchButtonId(resp.body)
        nextPageButtonId = JsfParser.extractPrivateNextPageButtonId(resp.body)
        lastSearchFilters = null
        lastSearchPage = 1
        lastSearchTotalRecords = -1
        lastSessionOffers = emptyList()
        activeProvince = "-1"
        return resp.body
    }

    private suspend fun fetchCitiesLocked(provinceId: String): List<SelectOption> {
        val resp = network.postSearchAjax(
            "/paginas/procesos/busquedaOferta.jsf",
            listOf(
                "javax.faces.partial.ajax" to "true",
                "javax.faces.source" to "formBuscaOferta:provincia",
                "javax.faces.partial.execute" to "formBuscaOferta",
                "javax.faces.partial.render" to "formBuscaOferta:filtrosBusca",
                "javax.faces.behavior.event" to "valueChange",
                "javax.faces.partial.event" to "change",
                "formBuscaOferta" to "formBuscaOferta",
                "formBuscaOferta:provincia_input" to provinceId,
                "formBuscaOferta:ciudad_input" to "-1",
                "formBuscaOferta:areaLaboral_input" to "-1",
                "formBuscaOferta:remuneracion_input" to "-1",
                "javax.faces.ViewState" to viewState
            )
        )
        JsfParser.extractXmlViewState(resp.body)?.let { viewState = it }
        activeProvince = provinceId
        val cdata = JsfParser.extractCdata(resp.body, "formBuscaOferta:filtrosBusca") ?: resp.body
        return JsfParser.parseSelectOptions(cdata, "formBuscaOferta:ciudad_input")
    }

    private suspend fun executePrivateSearchWithRetryLocked(filters: SearchFilters): SearchPageResult {
        return try {
            executePrivateSearchLocked(filters)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            initSessionLocked(clearCookies = true)
            executePrivateSearchLocked(filters)
        }
    }

    private suspend fun executePrivateSearchLocked(filters: SearchFilters): SearchPageResult {
        if (isPrivateSessionStale()) {
            initSessionLocked(clearCookies = true)
        }

        // CRITICAL RULE 1: Keep server-side province & ciudad SelectItems in sync on EVERY province change,
        // including switching BACK from a specific province to "-1" ("Todas").
        if (activeProvince != filters.provincia) {
            if (filters.provincia == "-1") {
                initSessionLocked(clearCookies = false)
            } else {
                fetchCitiesLocked(filters.provincia)
            }
        }

        val targetPage = filters.pagina.coerceAtLeast(1)
        val filterSig = filters.filterSignature()

        // Ensure server-side filter state is established whenever filters change or requesting page 1
        val needsFilterSubmit = lastSearchFilters != filterSig || targetPage == 1

        var latestResult: SearchPageResult? = null
        if (needsFilterSubmit) {
            latestResult = postSearchPageLocked(
                filters = filters.copy(pagina = 1),
                sourceId = searchButtonId
            )
            lastSearchFilters = filterSig
            lastSearchFiltersObj = filters.copy(pagina = 1)
            lastSearchPage = latestResult.currentPage
            lastSearchTotalRecords = latestResult.totalRecords
            lastSessionOffers = latestResult.offers
        }

        if (targetPage > 1 && lastSearchPage != targetPage) {
            // Direct single-request page jump via PrimeFaces SelectOneMenu valueChange
            val jumped = postDirectPageChangeLocked(targetPage)
            if (jumped.currentPage == targetPage) {
                latestResult = jumped
                lastSearchPage = jumped.currentPage
                lastSearchTotalRecords = jumped.totalRecords
                lastSessionOffers = jumped.offers
            } else {
                // Fallback to step-by-step Next (+1) button if dropdown jump didn't land on targetPage
                if (targetPage < lastSearchPage) {
                    latestResult = postSearchPageLocked(
                        filters = filters.copy(pagina = 1),
                        sourceId = searchButtonId
                    )
                    lastSearchPage = 1
                    lastSearchTotalRecords = latestResult.totalRecords
                    lastSessionOffers = latestResult.offers
                }
                while (lastSearchPage < targetPage) {
                    val nextPage = lastSearchPage + 1
                    latestResult = postSearchPageLocked(
                        filters = filters.copy(pagina = nextPage),
                        sourceId = nextPageButtonId
                    )
                    lastSearchPage = nextPage
                    lastSearchTotalRecords = latestResult.totalRecords
                    lastSessionOffers = latestResult.offers
                }
            }
        }

        return latestResult ?: postSearchPageLocked(
            filters = filters.copy(pagina = 1),
            sourceId = searchButtonId
        ).also {
            lastSearchTotalRecords = it.totalRecords
            lastSessionOffers = it.offers
        }
    }

    private suspend fun postDirectPageChangeLocked(targetPage: Int): SearchPageResult {
        val resp = network.postSearchAjax(
            "/paginas/procesos/busquedaOferta.jsf",
            listOf(
                "javax.faces.partial.ajax" to "true",
                "javax.faces.source" to "formBuscaOferta:pagina",
                "javax.faces.partial.execute" to "formBuscaOferta:pagina",
                "javax.faces.partial.render" to "formBuscaOferta",
                "javax.faces.behavior.event" to "valueChange",
                "javax.faces.partial.event" to "change",
                "formBuscaOferta" to "formBuscaOferta",
                "formBuscaOferta:pagina_input" to targetPage.toString(),
                "javax.faces.ViewState" to viewState
            )
        )
        if (resp.statusCode >= 500 ||
            !resp.body.contains("formBuscaOferta") ||
            JsfParser.hasPrivateSearchValidationError(resp.body)
        ) {
            throw PortalHttpException(resp.statusCode, "Sesión de búsqueda expirada")
        }
        JsfParser.extractXmlViewState(resp.body)?.let { viewState = it }
        val cdata = JsfParser.extractCdata(resp.body, "formBuscaOferta") ?: resp.body
        return JsfParser.parsePrivateSearchResult(cdata)
    }

    private suspend fun postSearchPageLocked(
        filters: SearchFilters,
        sourceId: String
    ): SearchPageResult {
        val isSearchSubmit = sourceId == searchButtonId
        val renderTarget = if (isSearchSubmit) {
            "formBuscaOferta formBuscaOferta:msg"
        } else {
            "formBuscaOferta"
        }
        val fields = mutableListOf(
            "javax.faces.partial.ajax" to "true",
            "javax.faces.source" to sourceId,
            "javax.faces.partial.execute" to "@all",
            "javax.faces.partial.render" to renderTarget,
            sourceId to sourceId,
            "formBuscaOferta" to "formBuscaOferta",
            "formBuscaOferta:ofertaNumero" to filters.ofertaNumero,
            "formBuscaOferta:vacante" to filters.vacante,
            "formBuscaOferta:fechaDesdeCal_input" to "",
            "formBuscaOferta:fechaHastaCal_input" to "",
            "formBuscaOferta:provincia_input" to filters.provincia,
            "formBuscaOferta:ciudad_input" to filters.ciudad,
            "formBuscaOferta:areaLaboral_input" to filters.area,
            "formBuscaOferta:remuneracion_input" to filters.remuneracion,
            "formBuscaOferta:conocimientosCargo" to "",
            "formBuscaOferta:empleoVerdeId" to ""
        )
        // Only send pagina_input when the previous search actually rendered pages;
        // sending "1" after a 0-result query causes PrimeFaces SelectOneMenu validation abort.
        if (lastSearchTotalRecords != 0 || !isSearchSubmit) {
            fields += "formBuscaOferta:pagina_input" to filters.pagina.toString()
        }
        fields += "javax.faces.ViewState" to viewState

        val resp = network.postSearchAjax("/paginas/procesos/busquedaOferta.jsf", fields)
        if (resp.statusCode >= 500 ||
            !resp.body.contains("formBuscaOferta") ||
            JsfParser.hasPrivateSearchValidationError(resp.body)
        ) {
            throw PortalHttpException(resp.statusCode, "Sesión de búsqueda expirada")
        }
        JsfParser.extractXmlViewState(resp.body)?.let { viewState = it }
        val cdata = JsfParser.extractCdata(resp.body, "formBuscaOferta") ?: resp.body
        if (isSearchSubmit && !JsfParser.verifyPrivateSearchFiltersApplied(cdata, filters)) {
            throw PortalHttpException(resp.statusCode, "Filtros no aplicados por el portal")
        }
        return JsfParser.parsePrivateSearchResult(cdata)
    }

    private fun extractIdFromResponse(location: String, body: String): String? {
        return Regex("""idOfeLab=(\d+)""").find(location)?.groupValues?.get(1)
            ?: Regex("""idOfeLab=(\d+)""").find(body)?.groupValues?.get(1)
    }

    /**
     * Resolves an offer's `idOfeLab` by querying its exact `OFERTA-...` code on an isolated
     * ephemeral JSF session. Used whenever an offer is opened from Alerts or Saved Offers so
     * positional row actionIds never resolve to the wrong vacancy in the foreground session.
     */
    private suspend fun resolveOfferIdByCodeIsolated(offerCode: String): String? {
        return runCatchingNonCancellation { resolveOfferSummaryAndIdByCodeIsolated(offerCode)?.second }.getOrNull()
    }

    /**
     * Queries an exact `OFERTA-...` code on an isolated ephemeral JSF session, returning both the
     * live [OfferSummary] (salary, location, daysAgo, company, title) and its resolved `idOfeLab`.
     * Returns `null` when the portal confirms the offer is no longer present in active search results.
     * Throws on transient HTTP/network failures so callers never mistake an outage for an inactive offer.
     */
    private suspend fun resolveOfferSummaryAndIdByCodeIsolated(offerCode: String): Pair<OfferSummary, String>? {
        val session = network.createIsolatedSearchSession()
        val initResp = session.get("/paginas/procesos/busquedaOferta.jsf")
        if (initResp.statusCode >= 500) {
            throw PortalHttpException(initResp.statusCode, "El portal oficial respondió con error ${initResp.statusCode}")
        }
        var isoViewState = JsfParser.extractHtmlViewState(initResp.body)
            ?: throw IllegalStateException("No se pudo iniciar la búsqueda en el portal")
        val isoSearchBtn = JsfParser.extractPrivateSearchButtonId(initResp.body)

        val searchFields = mutableListOf(
            "javax.faces.partial.ajax" to "true",
            "javax.faces.source" to isoSearchBtn,
            "javax.faces.partial.execute" to "@all",
            "javax.faces.partial.render" to "formBuscaOferta formBuscaOferta:msg",
            isoSearchBtn to isoSearchBtn,
            "formBuscaOferta" to "formBuscaOferta",
            "formBuscaOferta:ofertaNumero" to offerCode,
            "formBuscaOferta:vacante" to "",
            "formBuscaOferta:fechaDesdeCal_input" to "",
            "formBuscaOferta:fechaHastaCal_input" to "",
            "formBuscaOferta:provincia_input" to "-1",
            "formBuscaOferta:ciudad_input" to "-1",
            "formBuscaOferta:areaLaboral_input" to "-1",
            "formBuscaOferta:remuneracion_input" to "-1",
            "formBuscaOferta:conocimientosCargo" to "",
            "formBuscaOferta:empleoVerdeId" to ""
        )
        if (initResp.body.contains("formBuscaOferta:pagina_input")) {
            searchFields += "formBuscaOferta:pagina_input" to "1"
        }
        searchFields += "javax.faces.ViewState" to isoViewState

        val searchResp = session.postAjax("/paginas/procesos/busquedaOferta.jsf", searchFields)
        if (searchResp.statusCode >= 500 || JsfParser.hasPrivateSearchValidationError(searchResp.body)) {
            throw PortalHttpException(searchResp.statusCode, "No se pudo consultar la oferta en el portal")
        }
        JsfParser.extractXmlViewState(searchResp.body)?.let { isoViewState = it }
        val cdata = JsfParser.extractCdata(searchResp.body, "formBuscaOferta") ?: searchResp.body
        if (!JsfParser.verifyPrivateSearchFiltersApplied(cdata, SearchFilters(ofertaNumero = offerCode))) {
            throw IllegalStateException("El portal no aplicó el filtro de código de oferta")
        }
        val result = JsfParser.parsePrivateSearchResult(cdata)
        val matched = result.offers.firstOrNull { it.code.equals(offerCode, ignoreCase = true) }
            ?: return null

        val detailResp = session.postClassic(
            pathOrUrl = "/paginas/procesos/busquedaOferta.jsf",
            fields = listOf(
                "formBuscaOferta" to "formBuscaOferta",
                matched.actionId to matched.actionId,
                "javax.faces.ViewState" to isoViewState
            ),
            followRedirects = false
        )
        val resolvedId = extractIdFromResponse(detailResp.location.orEmpty(), detailResp.body)
            ?: return null
        return matched to resolvedId
    }

    override suspend fun resolveOfferId(offer: OfferSummary): Result<String> = runCatchingNonCancellation {
        if (offer.code.isNotBlank()) {
            codeMapDao.getIdByCode(offer.code)?.let { return@runCatchingNonCancellation it }
        }

        // If the offer has a code and is NOT currently rendered on the foreground search page
        // (e.g., opened from an Alert card or Saved Offers), resolve it directly by exact code
        // on an isolated session so positional row IDs can never open the wrong offer.
        val isOnCurrentForegroundPage = offer.code.isNotBlank() &&
            lastSessionOffers.any { it.code.equals(offer.code, ignoreCase = true) }
        if (offer.code.isNotBlank() && !isOnCurrentForegroundPage) {
            resolveOfferIdByCodeIsolated(offer.code)?.let { isolatedId ->
                codeMapDao.put(
                    CodeMapEntity(
                        offerCode = offer.code,
                        idOfeLab = isolatedId,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
                return@runCatchingNonCancellation isolatedId
            }
        }

        if (offer.actionId.isBlank()) {
            throw IllegalArgumentException("No se encontró identificador de acción para esta oferta")
        }
        searchMutex.withLock {
            val targetPage = offer.sourcePage.coerceAtLeast(1)
            var resolvedActionId = offer.actionId

            if (isPrivateSessionStale() || lastSearchPage != targetPage) {
                val synced = executePrivateSearchWithRetryLocked(
                    lastSearchFiltersObj.copy(pagina = targetPage)
                )
                if (offer.code.isNotBlank()) {
                    synced.offers.firstOrNull { it.code.equals(offer.code, ignoreCase = true) }
                        ?.actionId
                        ?.takeIf { it.isNotBlank() }
                        ?.let { resolvedActionId = it }
                }
            }

            var resp = network.postSearchClassic(
                pathOrUrl = "/paginas/procesos/busquedaOferta.jsf",
                fields = listOf(
                    "formBuscaOferta" to "formBuscaOferta",
                    resolvedActionId to resolvedActionId,
                    "javax.faces.ViewState" to viewState
                ),
                followRedirects = false
            )
            var id = extractIdFromResponse(resp.location.orEmpty(), resp.body)

            // Retry once after refreshing session + targetPage in case ViewState expired
            if (id == null) {
                initSessionLocked(clearCookies = true)
                val resynced = executePrivateSearchLocked(lastSearchFiltersObj.copy(pagina = targetPage))
                if (offer.code.isNotBlank()) {
                    resynced.offers.firstOrNull { it.code.equals(offer.code, ignoreCase = true) }
                        ?.actionId
                        ?.takeIf { it.isNotBlank() }
                        ?.let { resolvedActionId = it }
                }
                resp = network.postSearchClassic(
                    pathOrUrl = "/paginas/procesos/busquedaOferta.jsf",
                    fields = listOf(
                        "formBuscaOferta" to "formBuscaOferta",
                        resolvedActionId to resolvedActionId,
                        "javax.faces.ViewState" to viewState
                    ),
                    followRedirects = false
                )
                id = extractIdFromResponse(resp.location.orEmpty(), resp.body)
            }

            // Final exact-code fallback if foreground positional click still failed
            if (id == null && offer.code.isNotBlank()) {
                id = resolveOfferIdByCodeIsolated(offer.code)
            }

            val finalId = id
                ?: throw IllegalStateException("El portal no redirigió al detalle de la oferta")

            if (offer.code.isNotBlank()) {
                codeMapDao.put(
                    CodeMapEntity(
                        offerCode = offer.code,
                        idOfeLab = finalId,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
            finalId
        }
    }

    override suspend fun getOfferDetail(offer: OfferSummary): Result<OfferDetail> = runCatchingNonCancellation {
        val idOfeLab = resolveOfferId(offer).getOrThrow()
        getOfferDetailById(idOfeLab).getOrThrow()
    }

    override suspend fun getOfferDetailById(idOfeLab: String): Result<OfferDetail> = runCatchingNonCancellation {
        val cacheKey = "detail:v2:$idOfeLab"
        val cached = cacheDao.getByKey(cacheKey)
        if (cached != null && System.currentTimeMillis() - cached.updatedAtMillis < Brand.METADATA_CACHE_MS) {
            val detail = json.decodeFromString<OfferDetail>(cached.payloadJson)
            val endDate = detail.fields.entries.firstOrNull { (k, _) ->
                k.contains("finalización", ignoreCase = true) || k.contains("finalizacion", ignoreCase = true)
            }?.value
            val expired = PortalDateUtils.isOfferExpired(endDate)
            if (expired && detail.code.isNotBlank()) {
                removeExpiredSavedOffer(detail.code)
            }
            return@runCatchingNonCancellation detail.copy(expired = expired, active = !expired && !detail.notFound)
        }

        val url = "${Brand.BASE_URL}/paginas/ofertas/verOferta.jsf?idOfeLab=$idOfeLab"
        val resp = network.getSearch("/paginas/ofertas/verOferta.jsf?idOfeLab=$idOfeLab")
        if (resp.statusCode == 404 || resp.statusCode >= 500) {
            return@runCatchingNonCancellation OfferDetail(
                idOfeLab = idOfeLab,
                url = url,
                active = false,
                expired = true,
                notFound = true
            )
        }

        val detail = JsfParser.parseOfferDetail(idOfeLab, url, resp.body)
        if (detail.code.isNotBlank()) {
            codeMapDao.put(
                CodeMapEntity(
                    offerCode = detail.code,
                    idOfeLab = idOfeLab,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
        if (detail.expired && detail.code.isNotBlank()) {
            removeExpiredSavedOffer(detail.code)
        }
        cacheDao.put(
            CacheEntryEntity(
                key = cacheKey,
                payloadJson = json.encodeToString(detail),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        detail
    }

    override suspend fun toggleSaveOffer(offer: OfferSummary) {
        val key = offer.code.ifBlank { "${offer.company}:${offer.title}" }
        val existing = savedOffersDao.getByKey(key)
        if (existing != null) {
            savedOffersDao.deleteByKey(key)
        } else {
            savedOffersDao.insert(
                SavedOfferEntity(
                    codeOrKey = key,
                    offerJson = json.encodeToString(offer),
                    savedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun removeExpiredSavedOffer(code: String) {
        if (code.isNotBlank()) {
            savedOffersDao.deleteByKey(code)
        }
    }

    override suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        recentSearchesDao.upsert(
            RecentSearchEntity(
                query = trimmed,
                searchedAtMillis = System.currentTimeMillis()
            )
        )
        recentSearchesDao.trimToMax()
    }

    override suspend fun clearCacheAndRecentSearches() {
        cacheDao.clearAll()
        recentSearchesDao.clearAll()
    }

    override suspend fun searchPublicInstitutions(
        query: String,
        page: Int
    ): Result<PublicInstitutionsPageResult> = runCatchingNonCancellation {
        publicMutex.withLock {
            try {
                executePublicSearchLocked(query = query, page = page, forceFreshSession = false)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                executePublicSearchLocked(query = query, page = page, forceFreshSession = true)
            }
        }
    }

    private suspend fun executePublicSearchLocked(
        query: String,
        page: Int,
        forceFreshSession: Boolean
    ): PublicInstitutionsPageResult {
        val trimmedQuery = query.trim()

        if (page == 1 && trimmedQuery.isBlank()) {
            initPublicSessionLocked(clearCookies = forceFreshSession || isPublicSessionStale())
            val resp = network.postSearchAjax(
                "/paginas/procesos/busquedaOfertaPublica.jsf",
                listOf(
                    "javax.faces.partial.ajax" to "true",
                    "javax.faces.source" to "formBuscaPublica:itemsTable",
                    "javax.faces.partial.execute" to "formBuscaPublica:itemsTable",
                    "javax.faces.partial.render" to "formBuscaPublica:itemsTable",
                    "formBuscaPublica:itemsTable_sorting" to "true",
                    "formBuscaPublica:itemsTable_sortKey" to "formBuscaPublica:itemsTable:j_idt32",
                    "formBuscaPublica:itemsTable_sortDir" to "-1",
                    "formBuscaPublica" to "formBuscaPublica",
                    "formBuscaPublica:j_idt17" to "",
                    "javax.faces.ViewState" to publicViewState
                )
            )
            if (resp.statusCode >= 500 || resp.body.contains("ViewExpiredException", ignoreCase = true)) {
                throw PortalHttpException(resp.statusCode, "Sesión del sector público expirada")
            }
            JsfParser.extractXmlViewState(resp.body)?.let { publicViewState = it }
            val cdata = JsfParser.extractCdata(resp.body, "formBuscaPublica:itemsTable") ?: resp.body
            val (rawList, pageInfo) = JsfParser.parsePublicInstitutions(cdata)
            val filtered = filterActivePublicPage(
                rawList = rawList,
                currentPage = pageInfo.first,
                portalTotalPages = pageInfo.second
            )
            publicTotalPages = filtered.totalPages
            return filtered
        }

        if (forceFreshSession || isPublicSessionStale()) {
            initPublicSessionLocked(clearCookies = true)
        }

        if (trimmedQuery.isNotBlank() && page == 1) {
            val resp = network.postSearchAjax(
                "/paginas/procesos/busquedaOfertaPublica.jsf",
                listOf(
                    "javax.faces.partial.ajax" to "true",
                    "javax.faces.source" to "formBuscaPublica:j_idt18",
                    "javax.faces.partial.execute" to "formBuscaPublica:j_idt17 formBuscaPublica:j_idt18",
                    "javax.faces.partial.render" to "formBuscaPublica:itemsPanel",
                    "formBuscaPublica" to "formBuscaPublica",
                    "formBuscaPublica:j_idt17" to trimmedQuery,
                    "javax.faces.ViewState" to publicViewState
                )
            )
            if (resp.statusCode >= 500 || resp.body.contains("ViewExpiredException", ignoreCase = true)) {
                throw PortalHttpException(resp.statusCode, "Sesión del sector público expirada")
            }
            JsfParser.extractXmlViewState(resp.body)?.let { publicViewState = it }
            val cdata = JsfParser.extractCdata(resp.body, "formBuscaPublica:itemsPanel") ?: resp.body
            val (rawList, pageInfo) = JsfParser.parsePublicInstitutions(cdata)
            val filtered = filterActivePublicPage(
                rawList = rawList,
                currentPage = pageInfo.first,
                portalTotalPages = pageInfo.second
            )
            publicTotalPages = filtered.totalPages
            return filtered
        }

        val first = (page - 1) * PUBLIC_PAGE_SIZE
        val resp = network.postSearchAjax(
            "/paginas/procesos/busquedaOfertaPublica.jsf",
            listOf(
                "javax.faces.partial.ajax" to "true",
                "javax.faces.source" to "formBuscaPublica:itemsTable",
                "javax.faces.partial.execute" to "formBuscaPublica:itemsTable",
                "javax.faces.partial.render" to "formBuscaPublica:itemsTable",
                "formBuscaPublica:itemsTable_pagination" to "true",
                "formBuscaPublica:itemsTable_first" to first.toString(),
                "formBuscaPublica:itemsTable_rows" to PUBLIC_PAGE_SIZE.toString(),
                "formBuscaPublica" to "formBuscaPublica",
                "formBuscaPublica:j_idt17" to trimmedQuery,
                "javax.faces.ViewState" to publicViewState
            )
        )
        if (resp.statusCode >= 500 || resp.body.contains("ViewExpiredException", ignoreCase = true)) {
            throw PortalHttpException(resp.statusCode, "Sesión del sector público expirada")
        }
        JsfParser.extractXmlViewState(resp.body)?.let { publicViewState = it }
        val cdata = JsfParser.extractCdata(resp.body, "formBuscaPublica:itemsTable") ?: resp.body
        val (rawList, pageInfo) = JsfParser.parsePublicInstitutions(cdata)
        val filtered = filterActivePublicPage(
            rawList = rawList,
            currentPage = page,
            portalTotalPages = maxOf(publicTotalPages, pageInfo.second)
        )
        publicTotalPages = filtered.totalPages
        return filtered
    }

    companion object {
        private const val PUBLIC_PAGE_SIZE = 5

        /**
         * Filters out every institution with 0 active vacancies, orders descending by active
         * vacancies, and stops pagination once the zero-vacancy tail is reached.
         */
        fun filterActivePublicPage(
            rawList: List<com.example.domain.model.PublicInstitution>,
            currentPage: Int,
            portalTotalPages: Int
        ): PublicInstitutionsPageResult {
            val active = rawList
                .filter { it.vacanciesCount > 0 }
                .sortedByDescending { it.vacanciesCount }

            val reachedInactiveTail = active.isEmpty() ||
                active.size < rawList.size ||
                active.size < PUBLIC_PAGE_SIZE

            val effectiveTotalPages = if (reachedInactiveTail) {
                currentPage.coerceAtLeast(1)
            } else {
                portalTotalPages.coerceAtLeast(currentPage).coerceAtLeast(1)
            }

            return PublicInstitutionsPageResult(
                institutions = active,
                currentPage = currentPage.coerceAtLeast(1),
                totalPages = effectiveTotalPages
            )
        }
    }

    private suspend fun initPublicSessionLocked(clearCookies: Boolean = false): String {
        if (clearCookies) {
            network.searchCookies.clear()
            network.evictIdleConnections()
            viewState = ""
            privateSessionInitializedAt = 0L
        }
        var resp = network.getSearch("/paginas/procesos/busquedaOfertaPublica.jsf")
        if (resp.statusCode >= 500) {
            network.searchCookies.clear()
            network.evictIdleConnections()
            viewState = ""
            privateSessionInitializedAt = 0L
            resp = network.getSearch("/paginas/procesos/busquedaOfertaPublica.jsf")
        }
        if (resp.statusCode >= 500) {
            throw PortalHttpException(resp.statusCode, "Error ${resp.statusCode} al consultar sector público")
        }
        publicViewState = JsfParser.extractHtmlViewState(resp.body)
            ?: throw IllegalStateException("No se pudo inicializar el buscador del sector público")
        publicSessionInitializedAt = System.currentTimeMillis()
        return resp.body
    }

    override suspend fun getInstitutionVacancies(
        institutionName: String,
        actionId: String,
        page: Int
    ): Result<PublicVacanciesPageResult> = runCatchingNonCancellation {
        publicMutex.withLock {
            if (isPublicSessionStale()) initPublicSessionLocked(clearCookies = true)
            val resp = if (page <= 1) {
                network.postSearchAjax(
                    "/paginas/procesos/busquedaOfertaPublica.jsf",
                    listOf(
                        "javax.faces.partial.ajax" to "true",
                        "javax.faces.source" to actionId,
                        "javax.faces.partial.execute" to "@all",
                        "javax.faces.partial.render" to "vacantesModal",
                        actionId to actionId,
                        "formBuscaPublica" to "formBuscaPublica",
                        "javax.faces.ViewState" to publicViewState
                    )
                )
            } else {
                val first = (page - 1) * 5
                network.postSearchAjax(
                    "/paginas/procesos/busquedaOfertaPublica.jsf",
                    listOf(
                        "javax.faces.partial.ajax" to "true",
                        "javax.faces.source" to "vacantesMpForm:vacantesTableMp",
                        "javax.faces.partial.execute" to "vacantesMpForm:vacantesTableMp",
                        "javax.faces.partial.render" to "vacantesMpForm:vacantesTableMp",
                        "vacantesMpForm:vacantesTableMp_pagination" to "true",
                        "vacantesMpForm:vacantesTableMp_first" to first.toString(),
                        "vacantesMpForm:vacantesTableMp_rows" to "5",
                        "vacantesMpForm" to "vacantesMpForm",
                        "javax.faces.ViewState" to publicViewState
                    )
                )
            }
            JsfParser.extractXmlViewState(resp.body)?.let { publicViewState = it }
            val cdata = JsfParser.extractCdata(resp.body, "vacantesModal")
                ?: JsfParser.extractCdata(resp.body, "vacantesMpForm:vacantesTableMp")
                ?: resp.body
            val (vacancies, pageInfo) = JsfParser.parsePublicVacancies(cdata)
            publicVacancyModalPage = pageInfo.first
            PublicVacanciesPageResult(
                institutionName = institutionName,
                vacancies = vacancies,
                currentPage = if (page <= 1) pageInfo.first else page,
                totalPages = pageInfo.second
            )
        }
    }

    override suspend fun downloadPublicBasesPdf(pdfActionId: String): Result<ByteArray> = runCatchingNonCancellation {
        publicMutex.withLock {
            val resp = network.postSearchClassic(
                pathOrUrl = "/paginas/procesos/busquedaOfertaPublica.jsf",
                fields = listOf(
                    "vacantesMpForm" to "vacantesMpForm",
                    pdfActionId to pdfActionId,
                    "javax.faces.ViewState" to publicViewState
                ),
                followRedirects = true,
                expectBinary = true
            )
            val bytes = resp.bytes ?: throw IllegalStateException("El servidor no devolvió el archivo PDF")
            if (bytes.size < 4 || String(bytes.copyOfRange(0, 4)) != "%PDF") {
                throw IllegalStateException("El documento de bases no está disponible temporalmente en el portal")
            }
            bytes
        }
    }

    private fun friendlyErrorMessage(err: Throwable): String = PortalErrorFormatter.friendlyMessage(err)
}
