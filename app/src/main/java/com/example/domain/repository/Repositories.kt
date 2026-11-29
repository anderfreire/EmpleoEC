package com.example.domain.repository

import com.example.domain.model.AlertCheckSummary
import com.example.domain.model.AlertRule
import com.example.domain.model.OfferDetail
import com.example.domain.model.OfferSummary
import com.example.domain.model.PublicInstitutionsPageResult
import com.example.domain.model.PublicVacanciesPageResult
import com.example.domain.model.SearchCatalogs
import com.example.domain.model.SearchFilters
import com.example.domain.model.SearchPageResult
import com.example.domain.model.SelectOption
import com.example.domain.model.SwrState
import kotlinx.coroutines.flow.Flow

interface JobsRepository {
    val savedOffers: Flow<List<OfferSummary>>
    val recentSearches: Flow<List<String>>

    suspend fun getCatalogs(forceRefresh: Boolean = false): Result<SearchCatalogs>
    suspend fun getCitiesByProvince(provinceId: String): Result<List<SelectOption>>
    fun searchPrivateOffersSwr(filters: SearchFilters, forceRefresh: Boolean = false): Flow<SwrState<SearchPageResult>>
    suspend fun searchPrivateOffersDirect(filters: SearchFilters): Result<SearchPageResult>
    suspend fun searchPrivateOffersIsolated(filters: SearchFilters, maxPages: Int = 1): Result<SearchPageResult>
    suspend fun resolveOfferId(offer: OfferSummary): Result<String>
    suspend fun getOfferDetail(offer: OfferSummary): Result<OfferDetail>
    suspend fun getOfferDetailById(idOfeLab: String): Result<OfferDetail>

    suspend fun toggleSaveOffer(offer: OfferSummary)
    suspend fun removeExpiredSavedOffer(code: String)
    suspend fun addRecentSearch(query: String)
    suspend fun clearCacheAndRecentSearches()

    suspend fun searchPublicInstitutions(
        query: String,
        page: Int
    ): Result<PublicInstitutionsPageResult>

    suspend fun getInstitutionVacancies(
        institutionName: String,
        actionId: String,
        page: Int
    ): Result<PublicVacanciesPageResult>

    suspend fun downloadPublicBasesPdf(pdfActionId: String): Result<ByteArray>
}

interface AlertsRepository {
    val alerts: Flow<List<AlertRule>>
    val unreadCount: Flow<Int>

    suspend fun createAlertRule(
        name: String,
        filters: SearchFilters,
        labels: Map<String, String>
    ): Result<AlertRule>

    suspend fun toggleRuleEnabled(id: String, enabled: Boolean)
    suspend fun deleteRule(id: String)
    suspend fun markRuleRead(id: String)
    suspend fun migrateLegacyRulesIfNeeded(): Int
    suspend fun syncTotalsForFilters(filters: SearchFilters, totalRecords: Int)
    suspend fun hasEnabledRules(): Boolean
    suspend fun checkAllEnabledRules(): Result<AlertCheckSummary>
}

interface PreferencesRepository {
    val isDarkTheme: Flow<Boolean>

    suspend fun setDarkTheme(isDark: Boolean)
}
