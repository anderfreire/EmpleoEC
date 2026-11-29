package com.example.ui.screens.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AlertRule
import com.example.domain.model.SearchCatalogs
import com.example.domain.model.SearchFilters
import com.example.domain.model.SelectOption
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

@HiltViewModel
class AlertsViewModel @Inject constructor(
    private val alertsRepository: AlertsRepository,
    private val jobsRepository: JobsRepository
) : ViewModel() {

    val alerts: StateFlow<List<AlertRule>> = alertsRepository.alerts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _catalogs = MutableStateFlow(SearchCatalogs())
    val catalogs: StateFlow<SearchCatalogs> = _catalogs.asStateFlow()

    private val _cities = MutableStateFlow<List<SelectOption>>(listOf(SelectOption("-1", "Todas")))
    val cities: StateFlow<List<SelectOption>> = _cities.asStateFlow()

    private val _loadingCities = MutableStateFlow(false)
    val loadingCities: StateFlow<Boolean> = _loadingCities.asStateFlow()

    private val _isCheckingNow = MutableStateFlow(false)
    val isCheckingNow: StateFlow<Boolean> = _isCheckingNow.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var citiesJob: Job? = null

    init {
        viewModelScope.launch {
            jobsRepository.getCatalogs().onSuccess { _catalogs.value = it }
        }
        viewModelScope.launch {
            val migrated = runCatching { alertsRepository.migrateLegacyRulesIfNeeded() }.getOrDefault(0)
            if (migrated > 0) {
                _statusBanner.value = "Alertas sincronizadas y conteos actualizados."
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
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
                jobsRepository.getCitiesByProvince(provinceId)
                    .onSuccess { list ->
                        _cities.value = list.ifEmpty { listOf(SelectOption("-1", "Todas")) }
                    }
                    .onFailure {
                        _cities.value = listOf(SelectOption("-1", "Todas"))
                    }
            } finally {
                _loadingCities.value = false
            }
        }
    }

    fun resetCities() {
        citiesJob?.cancel()
        _cities.value = listOf(SelectOption("-1", "Todas"))
        _loadingCities.value = false
    }

    fun createRule(filters: SearchFilters) {
        viewModelScope.launch {
            val cleanFilters = filters.copy(ofertaNumero = "", pagina = 1)
            val provLabel = _catalogs.value.provinces.firstOrNull { it.value == cleanFilters.provincia }?.label ?: "Todas"
            val cityLabel = _cities.value.firstOrNull { it.value == cleanFilters.ciudad }?.label ?: "Todas"
            val areaLabel = _catalogs.value.areas.firstOrNull { it.value == cleanFilters.area }?.label ?: "Todas"
            val salLabel = _catalogs.value.salaries.firstOrNull { it.value == cleanFilters.remuneracion }?.label ?: "Todos"
            alertsRepository.createAlertRule(
                name = "",
                filters = cleanFilters,
                labels = mapOf(
                    "provincia" to provLabel,
                    "ciudad" to cityLabel,
                    "area" to areaLabel,
                    "remuneracion" to salLabel
                )
            ).onSuccess { rule ->
                _statusBanner.value = "${rule.name} creada. Te avisaremos cuando aparezcan nuevas vacantes."
            }.onFailure {
                _statusBanner.value = "No se pudo crear la alerta."
            }
        }
    }

    fun toggleRule(id: String, enabled: Boolean) {
        viewModelScope.launch {
            alertsRepository.toggleRuleEnabled(id, enabled)
        }
    }

    fun deleteRule(id: String) {
        viewModelScope.launch {
            alertsRepository.deleteRule(id)
        }
    }

    fun markRead(id: String) {
        viewModelScope.launch {
            alertsRepository.markRuleRead(id)
        }
    }

    fun checkNow() {
        if (_isCheckingNow.value) return
        viewModelScope.launch {
            _isCheckingNow.value = true
            try {
                alertsRepository.checkAllEnabledRules()
                    .onSuccess { summary ->
                        val count = summary.totalNewOffers
                        _statusBanner.value = when {
                            count > 0 && summary.failedCount > 0 ->
                                "Se encontraron $count nuevas vacantes (${summary.failedCount} alertas no respondieron)."
                            count > 0 ->
                                "Se encontraron $count nuevas vacantes."
                            summary.migratedCount > 0 && summary.failedCount == 0 ->
                                "Alertas sincronizadas y conteos actualizados."
                            summary.failedCount > 0 && summary.checkedCount == 0 ->
                                "No se pudo consultar el portal en este momento. Intenta nuevamente."
                            summary.failedCount > 0 ->
                                "No se pudieron revisar ${summary.failedCount} alertas. Intenta nuevamente."
                            else ->
                                "Todo al día. No hay vacantes nuevas desde la última revisión."
                        }
                    }
                    .onFailure {
                        _statusBanner.value = "No se pudo revisar el portal en este momento."
                    }
            } finally {
                _isCheckingNow.value = false
            }
        }
    }
}
