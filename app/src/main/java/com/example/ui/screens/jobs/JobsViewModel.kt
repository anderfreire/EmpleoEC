package com.example.ui.screens.jobs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PdfOpener
import com.example.data.network.PortalErrorFormatter
import com.example.domain.model.OfferDetail
import com.example.domain.model.OfferSummary
import com.example.domain.model.PublicInstitutionsPageResult
import com.example.domain.model.PublicVacanciesPageResult
import com.example.domain.model.SearchCatalogs
import com.example.domain.model.SearchFilters
import com.example.domain.model.SearchPageResult
import com.example.domain.model.SelectOption
import com.example.domain.model.SwrState
import com.example.domain.repository.AlertsRepository
import com.example.domain.repository.JobsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class JobsSegment(val label: String) {
    PRIVADAS("Privadas"),
    PUBLICO("Público")
}

@HiltViewModel
class JobsViewModel @Inject constructor(
    private val jobsRepository: JobsRepository,
    private val alertsRepository: AlertsRepository,
    private val pdfOpener: PdfOpener
) : ViewModel() {

    private val _segment = MutableStateFlow(JobsSegment.PRIVADAS)
    val segment: StateFlow<JobsSegment> = _segment.asStateFlow()

    private val _filters = MutableStateFlow(SearchFilters())
    val filters: StateFlow<SearchFilters> = _filters.asStateFlow()

    private val _privateState = MutableStateFlow<SwrState<SearchPageResult>>(SwrState.Loading)
    val privateState: StateFlow<SwrState<SearchPageResult>> = _privateState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isLoadingMorePrivate = MutableStateFlow(false)
    val isLoadingMorePrivate: StateFlow<Boolean> = _isLoadingMorePrivate.asStateFlow()

    private val _privateLoadMoreError = MutableStateFlow<String?>(null)
    val privateLoadMoreError: StateFlow<String?> = _privateLoadMoreError.asStateFlow()

    private val _privateScrollResetVersion = MutableStateFlow(0)
    val privateScrollResetVersion: StateFlow<Int> = _privateScrollResetVersion.asStateFlow()

    private val _catalogs = MutableStateFlow(SearchCatalogs())
    val catalogs: StateFlow<SearchCatalogs> = _catalogs.asStateFlow()

    private val _cities = MutableStateFlow<List<SelectOption>>(listOf(SelectOption("-1", "Todas")))
    val cities: StateFlow<List<SelectOption>> = _cities.asStateFlow()

    private val _loadingCities = MutableStateFlow(false)
    val loadingCities: StateFlow<Boolean> = _loadingCities.asStateFlow()

    val savedOffers: StateFlow<List<OfferSummary>> = jobsRepository.savedOffers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSearches: StateFlow<List<String>> = jobsRepository.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Public Sector State
    private val _publicQuery = MutableStateFlow("")
    val publicQuery: StateFlow<String> = _publicQuery.asStateFlow()

    private val _publicState = MutableStateFlow<SwrState<PublicInstitutionsPageResult>>(SwrState.Loading)
    val publicState: StateFlow<SwrState<PublicInstitutionsPageResult>> = _publicState.asStateFlow()

    private val _vacanciesModalState = MutableStateFlow<SwrState<PublicVacanciesPageResult>?>(null)
    val vacanciesModalState: StateFlow<SwrState<PublicVacanciesPageResult>?> = _vacanciesModalState.asStateFlow()
    private var currentInstitutionActionId: String = ""
    private var currentInstitutionName: String = ""

    // Offer Detail State
    private val _selectedOfferSummary = MutableStateFlow<OfferSummary?>(null)
    val selectedOfferSummary: StateFlow<OfferSummary?> = _selectedOfferSummary.asStateFlow()

    private val _offerDetailState = MutableStateFlow<SwrState<OfferDetail>?>(null)
    val offerDetailState: StateFlow<SwrState<OfferDetail>?> = _offerDetailState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var privateSearchJob: Job? = null
    private var loadMorePrivateJob: Job? = null
    private var refreshPrivateJob: Job? = null
    private var citiesJob: Job? = null
    private var offerDetailJob: Job? = null
    private var publicSearchJob: Job? = null
    private var vacanciesModalJob: Job? = null

    init {
        loadCatalogs()
        runPrivateSearch(forceRefresh = false)
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun selectSegment(segment: JobsSegment) {
        _segment.value = segment
        if (segment == JobsSegment.PUBLICO && _publicState.value is SwrState.Loading) {
            loadPublicInstitutions(page = 1)
        }
    }

    fun loadCatalogs() {
        viewModelScope.launch {
            jobsRepository.getCatalogs().onSuccess {
                _catalogs.value = it
            }
        }
    }

    fun loadCitiesForProvince(provinceId: String) {
        citiesJob?.cancel()
        if (provinceId == "-1" || provinceId.isBlank()) {
            _cities.value = listOf(SelectOption("-1", "Todas"))
            _loadingCities.value = false
            return
        }
        citiesJob = viewModelScope.launch {
            _loadingCities.value = true
            try {
                jobsRepository.getCitiesByProvince(provinceId).onSuccess { list ->
                    _cities.value = list.ifEmpty { listOf(SelectOption("-1", "Todas")) }
                }
            } finally {
                _loadingCities.value = false
            }
        }
    }

    fun searchWithQuery(query: String) {
        val updated = _filters.value.copy(vacante = query.trim(), pagina = 1)
        _filters.value = updated
        _privateScrollResetVersion.value += 1
        if (query.isNotBlank()) {
            viewModelScope.launch { jobsRepository.addRecentSearch(query.trim()) }
        }
        runPrivateSearch(forceRefresh = false)
    }

    fun applyFilters(newFilters: SearchFilters) {
        _filters.value = newFilters.copy(pagina = 1)
        _privateScrollResetVersion.value += 1
        if (newFilters.vacante.isNotBlank()) {
            viewModelScope.launch { jobsRepository.addRecentSearch(newFilters.vacante.trim()) }
        }
        runPrivateSearch(forceRefresh = false)
    }

    /**
     * Applies filters from a tapped Alert rule cleanly without racing city loading against
     * the private search session, and refreshes fresh results from the portal.
     */
    fun applyAlertFilters(alertFilters: SearchFilters) {
        val clean = alertFilters.copy(ofertaNumero = "", pagina = 1)
        _segment.value = JobsSegment.PRIVADAS
        _filters.value = clean
        _privateScrollResetVersion.value += 1

        refreshPrivateJob?.cancel()
        loadMorePrivateJob?.cancel()
        privateSearchJob?.cancel()
        _isRefreshing.value = false
        _isLoadingMorePrivate.value = false
        _privateLoadMoreError.value = null

        privateSearchJob = viewModelScope.launch {
            if (clean.provincia == "-1" || clean.provincia.isBlank()) {
                _cities.value = listOf(SelectOption("-1", "Todas"))
                _loadingCities.value = false
            } else {
                _loadingCities.value = true
                jobsRepository.getCitiesByProvince(clean.provincia).onSuccess { list ->
                    _cities.value = list.ifEmpty { listOf(SelectOption("-1", "Todas")) }
                }
                _loadingCities.value = false
            }
            if (clean.vacante.isNotBlank()) {
                jobsRepository.addRecentSearch(clean.vacante.trim())
            }
            jobsRepository.searchPrivateOffersSwr(clean, forceRefresh = true).collect { state ->
                _privateState.value = state
                if (state is SwrState.Data && !state.fromCache) {
                    alertsRepository.syncTotalsForFilters(clean, state.value.totalRecords)
                }
            }
        }
    }

    fun clearFilters() {
        _filters.value = SearchFilters()
        _cities.value = listOf(SelectOption("-1", "Todas"))
        _privateScrollResetVersion.value += 1
        runPrivateSearch(forceRefresh = false)
    }

    fun loadNextPrivatePage() {
        val currentData = (_privateState.value as? SwrState.Data)?.value ?: return
        if (_isLoadingMorePrivate.value || _isRefreshing.value) return
        if (currentData.currentPage >= currentData.totalPages) return

        val nextPage = currentData.currentPage + 1
        val baseFilters = _filters.value
        val activeSig = baseFilters.filterSignature()

        loadMorePrivateJob?.cancel()
        loadMorePrivateJob = viewModelScope.launch {
            _isLoadingMorePrivate.value = true
            _privateLoadMoreError.value = null
            try {
                val result = jobsRepository.searchPrivateOffersDirect(baseFilters.copy(pagina = nextPage))
                // Ignore stale responses if user changed filters while request was in flight
                if (_filters.value.filterSignature() != activeSig) return@launch

                result.onSuccess { nextResult ->
                    val latest = (_privateState.value as? SwrState.Data)?.value ?: currentData
                    val merged = mergeUniqueOffers(latest.offers, nextResult.offers)
                    _privateState.value = SwrState.Data(
                        value = latest.copy(
                            offers = merged,
                            totalRecords = nextResult.totalRecords.coerceAtLeast(merged.size),
                            currentPage = nextResult.currentPage.coerceAtLeast(nextPage),
                            totalPages = nextResult.totalPages.coerceAtLeast(latest.totalPages)
                        ),
                        isRevalidating = false,
                        fromCache = false
                    )
                }.onFailure { err ->
                    _privateLoadMoreError.value = PortalErrorFormatter.friendlyMessage(
                        err,
                        fallback = "No se pudieron cargar más ofertas."
                    )
                }
            } finally {
                _isLoadingMorePrivate.value = false
            }
        }
    }

    fun retryLoadMorePrivate() {
        _privateLoadMoreError.value = null
        loadNextPrivatePage()
    }

    fun refreshPrivate() {
        if (_isRefreshing.value) return
        privateSearchJob?.cancel()
        loadMorePrivateJob?.cancel()
        _isLoadingMorePrivate.value = false
        _privateLoadMoreError.value = null

        val page1Filters = _filters.value.copy(pagina = 1)
        _filters.value = page1Filters

        refreshPrivateJob?.cancel()
        refreshPrivateJob = viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val hasVisibleData = _privateState.value is SwrState.Data
                val result = jobsRepository.searchPrivateOffersDirect(page1Filters)
                result.onSuccess { fresh ->
                    _privateState.value = SwrState.Data(
                        value = fresh,
                        isRevalidating = false,
                        fromCache = false
                    )
                    alertsRepository.syncTotalsForFilters(page1Filters, fresh.totalRecords)
                }.onFailure { err ->
                    if (hasVisibleData) {
                        _toastMessage.value = PortalErrorFormatter.friendlyMessage(
                            err,
                            fallback = "No se pudo actualizar. Intenta nuevamente."
                        )
                    } else {
                        _privateState.value = SwrState.Error(
                            message = PortalErrorFormatter.friendlyMessage(
                                err,
                                fallback = "No se pudo conectar con el portal oficial de empleo."
                            ),
                            isNetworkError = true
                        )
                    }
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private fun runPrivateSearch(forceRefresh: Boolean) {
        refreshPrivateJob?.cancel()
        loadMorePrivateJob?.cancel()
        _isRefreshing.value = false
        _isLoadingMorePrivate.value = false
        _privateLoadMoreError.value = null

        val page1Filters = _filters.value.copy(pagina = 1)
        _filters.value = page1Filters

        privateSearchJob?.cancel()
        privateSearchJob = viewModelScope.launch {
            jobsRepository.searchPrivateOffersSwr(page1Filters, forceRefresh).collect { state ->
                _privateState.value = state
                if (state is SwrState.Data && !state.fromCache) {
                    alertsRepository.syncTotalsForFilters(page1Filters, state.value.totalRecords)
                }
            }
        }
    }

    fun toggleSaveOffer(offer: OfferSummary) {
        viewModelScope.launch {
            jobsRepository.toggleSaveOffer(offer)
        }
    }

    fun createAlertFromFilters(filters: SearchFilters) {
        viewModelScope.launch {
            val cleanFilters = filters.copy(ofertaNumero = "", pagina = 1)
            val provLabel = _catalogs.value.provinces.firstOrNull { it.value == cleanFilters.provincia }?.label ?: "Todas"
            val cityLabel = _cities.value.firstOrNull { it.value == cleanFilters.ciudad }?.label ?: "Todas"
            val areaLabel = _catalogs.value.areas.firstOrNull { it.value == cleanFilters.area }?.label ?: "Todas"
            val salLabel = _catalogs.value.salaries.firstOrNull { it.value == cleanFilters.remuneracion }?.label ?: "Todos"
            val labels = mapOf(
                "provincia" to provLabel,
                "ciudad" to cityLabel,
                "area" to areaLabel,
                "remuneracion" to salLabel
            )
            alertsRepository.createAlertRule(name = "", filters = cleanFilters, labels = labels)
                .onSuccess { rule ->
                    _toastMessage.value = "Alerta creada: ${rule.name}"
                }
                .onFailure {
                    _toastMessage.value = "No se pudo crear la alerta"
                }
        }
    }

    fun openOfferDetail(offer: OfferSummary) {
        offerDetailJob?.cancel()
        _selectedOfferSummary.value = offer
        _offerDetailState.value = SwrState.Loading
        offerDetailJob = viewModelScope.launch {
            jobsRepository.getOfferDetail(offer)
                .onSuccess { detail ->
                    if (detail.expired || detail.notFound || !detail.active) {
                        if (offer.code.isNotBlank()) {
                            jobsRepository.removeExpiredSavedOffer(offer.code)
                        }
                        _offerDetailState.value = SwrState.Error(
                            "Esta oferta ya finalizó o fue retirada del portal oficial.",
                            isNetworkError = false
                        )
                    } else {
                        _offerDetailState.value = SwrState.Data(detail)
                    }
                }
                .onFailure { err ->
                    _offerDetailState.value = SwrState.Error(
                        PortalErrorFormatter.friendlyMessage(
                            err,
                            fallback = "No se pudo cargar el detalle de la oferta"
                        )
                    )
                }
        }
    }

    fun closeOfferDetail() {
        offerDetailJob?.cancel()
        _selectedOfferSummary.value = null
        _offerDetailState.value = null
    }

    // Public Sector Methods
    fun searchPublic(query: String) {
        _publicQuery.value = query
        loadPublicInstitutions(page = 1)
    }

    fun loadPublicInstitutions(page: Int) {
        publicSearchJob?.cancel()
        publicSearchJob = viewModelScope.launch {
            _publicState.value = SwrState.Loading
            jobsRepository.searchPublicInstitutions(
                query = _publicQuery.value,
                page = page
            ).onSuccess {
                _publicState.value = SwrState.Data(it)
            }.onFailure { err ->
                _publicState.value = SwrState.Error(
                    PortalErrorFormatter.friendlyMessage(
                        err,
                        fallback = "No se pudo consultar el sector público"
                    )
                )
            }
        }
    }

    fun openInstitutionVacancies(institutionName: String, actionId: String, page: Int = 1) {
        vacanciesModalJob?.cancel()
        currentInstitutionName = institutionName
        currentInstitutionActionId = actionId
        _vacanciesModalState.value = SwrState.Loading
        vacanciesModalJob = viewModelScope.launch {
            jobsRepository.getInstitutionVacancies(institutionName, actionId, page)
                .onSuccess { _vacanciesModalState.value = SwrState.Data(it) }
                .onFailure { err ->
                    _vacanciesModalState.value = SwrState.Error(
                        PortalErrorFormatter.friendlyMessage(
                            err,
                            fallback = "No se pudieron cargar las vacantes de la institución"
                        )
                    )
                }
        }
    }

    fun loadInstitutionVacanciesPage(page: Int) {
        openInstitutionVacancies(currentInstitutionName, currentInstitutionActionId, page)
    }

    fun closeInstitutionVacancies() {
        vacanciesModalJob?.cancel()
        _vacanciesModalState.value = null
    }

    fun downloadBasesPdf(code: String, pdfActionId: String) {
        viewModelScope.launch {
            _toastMessage.value = "Descargando bases PDF..."
            jobsRepository.downloadPublicBasesPdf(pdfActionId)
                .onSuccess { bytes ->
                    pdfOpener.saveAndOpenPdf("Bases_$code", bytes)
                        .onFailure { _toastMessage.value = "No hay visor de PDF disponible en el dispositivo" }
                }
                .onFailure { err ->
                    _toastMessage.value = err.message ?: "No se pudo descargar el PDF"
                }
        }
    }

    companion object {
        fun mergeUniqueOffers(
            existing: List<OfferSummary>,
            incoming: List<OfferSummary>
        ): List<OfferSummary> {
            if (incoming.isEmpty()) return existing
            val seen = HashSet<String>(existing.size + incoming.size)
            val merged = ArrayList<OfferSummary>(existing.size + incoming.size)
            for (offer in existing) {
                val key = offer.code.ifBlank { "${offer.company}:${offer.title}:${offer.location}" }
                if (seen.add(key)) {
                    merged.add(offer)
                }
            }
            for (offer in incoming) {
                val key = offer.code.ifBlank { "${offer.company}:${offer.title}:${offer.location}" }
                if (seen.add(key)) {
                    merged.add(offer)
                }
            }
            return merged
        }
    }
}
