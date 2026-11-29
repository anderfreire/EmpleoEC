package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class SelectOption(
    val value: String,
    val label: String
)

@Serializable
data class SearchFilters(
    val vacante: String = "",
    val ofertaNumero: String = "",
    val provincia: String = "-1",
    val ciudad: String = "-1",
    val area: String = "-1",
    val remuneracion: String = "-1",
    val pagina: Int = 1
) {
    fun filterSignature(): String =
        "$vacante|$ofertaNumero|$provincia|$ciudad|$area|$remuneracion"

    fun hasActiveFilters(): Boolean =
        vacante.isNotBlank() ||
            ofertaNumero.isNotBlank() ||
            provincia != "-1" ||
            ciudad != "-1" ||
            area != "-1" ||
            remuneracion != "-1"
}

@Serializable
data class OfferSummary(
    val index: Int = 0,
    val actionId: String = "",
    val code: String = "",
    val title: String = "",
    val company: String = "",
    val salaryRange: String = "",
    val location: String = "",
    val daysAgo: Int? = null,
    val sourcePage: Int = 1
)

@Serializable
data class OfferDetail(
    val idOfeLab: String,
    val url: String = "",
    val code: String = "",
    val active: Boolean = true,
    val expired: Boolean = false,
    val notFound: Boolean = false,
    val fields: Map<String, String> = emptyMap()
)

@Serializable
data class PublicInstitution(
    val index: Int = 0,
    val actionId: String = "",
    val name: String = "",
    val vacanciesLabel: String = "",
    val vacanciesCount: Int = 0,
    val email: String = "",
    val phone: String = ""
)

@Serializable
data class PublicVacancy(
    val index: Int = 0,
    val code: String = "",
    val title: String = "",
    val vacancies: String = "",
    val rmu: String = "",
    val location: String = "",
    val pdfActionId: String = "",
    val stage: String = ""
)

@Serializable
data class AlertRule(
    val id: String,
    val name: String,
    val filters: SearchFilters,
    val labels: Map<String, String> = emptyMap(),
    val enabled: Boolean = true,
    val seenCodes: List<String> = emptyList(),
    val unreadOffers: List<OfferSummary> = emptyList(),
    val lastCheckedAt: Long? = null,
    val lastTotal: Int = 0,
    val createdAtMillis: Long = 0L,
    val engineVersion: Int = 1
)

data class AlertCheckSummary(
    val matches: List<Pair<AlertRule, List<OfferSummary>>> = emptyList(),
    val checkedCount: Int = 0,
    val failedCount: Int = 0,
    val migratedCount: Int = 0
) {
    val totalNewOffers: Int get() = matches.sumOf { it.second.size }
}

@Serializable
data class SearchCatalogs(
    val provinces: List<SelectOption> = emptyList(),
    val areas: List<SelectOption> = emptyList(),
    val salaries: List<SelectOption> = emptyList()
)

@Serializable
data class SearchPageResult(
    val offers: List<OfferSummary>,
    val totalRecords: Int,
    val currentPage: Int,
    val totalPages: Int
)

@Serializable
data class PublicInstitutionsPageResult(
    val institutions: List<PublicInstitution>,
    val currentPage: Int,
    val totalPages: Int
)

@Serializable
data class PublicVacanciesPageResult(
    val institutionName: String,
    val vacancies: List<PublicVacancy>,
    val currentPage: Int,
    val totalPages: Int
)

sealed interface SwrState<out T> {
    data object Loading : SwrState<Nothing>
    data class Data<T>(val value: T, val isRevalidating: Boolean = false, val fromCache: Boolean = false) : SwrState<T>
    data class Error(val message: String, val isNetworkError: Boolean = true) : SwrState<Nothing>
}
