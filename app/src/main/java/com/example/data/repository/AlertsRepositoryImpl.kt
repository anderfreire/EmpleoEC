package com.example.data.repository

import com.example.data.local.AlertRuleEntity
import com.example.data.local.AlertRulesDao
import com.example.domain.model.AlertCheckSummary
import com.example.domain.model.AlertRule
import com.example.domain.model.OfferSummary
import com.example.domain.model.SearchFilters
import com.example.data.network.runCatchingNonCancellation
import com.example.domain.repository.AlertsRepository
import com.example.domain.repository.JobsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlertsRepositoryImpl @Inject constructor(
    private val alertRulesDao: AlertRulesDao,
    private val jobsRepository: JobsRepository,
    private val json: Json
) : AlertsRepository {

    private val checkMutex = Mutex()

    override val alerts: Flow<List<AlertRule>> = alertRulesDao.observeAll().map { list ->
        list.mapNotNull { entity ->
            runCatching { json.decodeFromString<AlertRule>(entity.ruleJson) }.getOrNull()
                ?.let { rule ->
                    if (rule.createdAtMillis > 0L) rule else rule.copy(createdAtMillis = entity.createdAtMillis)
                }
        }.mapIndexed { index, rule ->
            rule.copy(name = "Alerta ${index + 1}")
        }
    }

    override val unreadCount: Flow<Int> = alerts.map { list ->
        list.sumOf { it.unreadOffers.size }
    }

    override suspend fun createAlertRule(
        name: String,
        filters: SearchFilters,
        labels: Map<String, String>
    ): Result<AlertRule> = runCatchingNonCancellation {
        val cleanFilters = filters.copy(ofertaNumero = "", pagina = 1)
        // Seed up to SEED_MAX_PAGES (15 offers) on an isolated JSF session so existing offers
        // shifting up from page 2/3 never trigger false "new vacancy" alerts.
        // Propagate failures honestly instead of saving an empty baseline.
        val initialResult = jobsRepository.searchPrivateOffersIsolated(
            filters = cleanFilters,
            maxPages = SEED_MAX_PAGES
        ).getOrThrow()

        val seedCodes = initialResult.offers
            .map(::offerKey)
            .filter(String::isNotBlank)
            .distinct()
            .takeLast(MAX_SEEN_CODES)

        val now = System.currentTimeMillis()
        val nextNumber = alertRulesDao.getAllOnce().size + 1

        val rule = AlertRule(
            id = UUID.randomUUID().toString(),
            name = "Alerta $nextNumber",
            filters = cleanFilters,
            labels = labels,
            enabled = true,
            seenCodes = seedCodes,
            unreadOffers = emptyList(),
            lastCheckedAt = now,
            lastTotal = initialResult.totalRecords,
            createdAtMillis = now,
            engineVersion = CURRENT_ENGINE_VERSION
        )
        alertRulesDao.upsert(
            AlertRuleEntity(
                id = rule.id,
                ruleJson = json.encodeToString(rule),
                createdAtMillis = now
            )
        )
        rule
    }

    override suspend fun toggleRuleEnabled(id: String, enabled: Boolean) {
        val entity = alertRulesDao.getById(id) ?: return
        val rule = runCatching { json.decodeFromString<AlertRule>(entity.ruleJson) }.getOrNull() ?: return
        val updated = rule.copy(enabled = enabled)
        alertRulesDao.upsert(entity.copy(ruleJson = json.encodeToString(updated)))
    }

    override suspend fun deleteRule(id: String) {
        alertRulesDao.deleteById(id)
        val remaining = alertRulesDao.getAllOnce()
        remaining.forEachIndexed { index, entity ->
            val rule = runCatching { json.decodeFromString<AlertRule>(entity.ruleJson) }.getOrNull()
                ?: return@forEachIndexed
            val numberedName = "Alerta ${index + 1}"
            if (rule.name != numberedName) {
                alertRulesDao.upsert(entity.copy(ruleJson = json.encodeToString(rule.copy(name = numberedName))))
            }
        }
    }

    override suspend fun markRuleRead(id: String) {
        val entity = alertRulesDao.getById(id) ?: return
        val rule = runCatching { json.decodeFromString<AlertRule>(entity.ruleJson) }.getOrNull() ?: return
        val updated = rule.copy(unreadOffers = emptyList())
        alertRulesDao.upsert(entity.copy(ruleJson = json.encodeToString(updated)))
    }

    override suspend fun migrateLegacyRulesIfNeeded(): Int = checkMutex.withLock {
        val entities = alertRulesDao.getAllOnce()
        var migrated = 0
        entities.forEachIndexed { index, entity ->
            val rawRule = runCatching { json.decodeFromString<AlertRule>(entity.ruleJson) }.getOrNull()
                ?: return@forEachIndexed
            if (rawRule.engineVersion >= CURRENT_ENGINE_VERSION) return@forEachIndexed

            val numbered = rawRule.copy(name = "Alerta ${index + 1}")
            if (healLegacyRuleLocked(entity, numbered)) {
                migrated += 1
            }
        }
        migrated
    }

    override suspend fun syncTotalsForFilters(filters: SearchFilters, totalRecords: Int) {
        if (filters.ofertaNumero.isNotBlank() || totalRecords < 0) return
        val targetSig = filters.copy(ofertaNumero = "", pagina = 1).filterSignature()
        val entities = alertRulesDao.getAllOnce()
        entities.forEach { entity ->
            val rule = runCatching { json.decodeFromString<AlertRule>(entity.ruleJson) }.getOrNull()
                ?: return@forEach
            val ruleSig = rule.filters.copy(ofertaNumero = "", pagina = 1).filterSignature()
            if (ruleSig == targetSig && rule.lastTotal != totalRecords) {
                val updated = rule.copy(lastTotal = totalRecords)
                alertRulesDao.upsert(entity.copy(ruleJson = json.encodeToString(updated)))
            }
        }
    }

    override suspend fun hasEnabledRules(): Boolean {
        return alertRulesDao.getAllOnce().any { entity ->
            val rule = runCatching { json.decodeFromString<AlertRule>(entity.ruleJson) }.getOrNull()
            rule != null && (rule.enabled || rule.engineVersion < CURRENT_ENGINE_VERSION)
        }
    }

    override suspend fun checkAllEnabledRules(): Result<AlertCheckSummary> = runCatchingNonCancellation {
        checkMutex.withLock {
            val entities = alertRulesDao.getAllOnce()
            val newlyMatched = mutableListOf<Pair<AlertRule, List<OfferSummary>>>()
            var checkedCount = 0
            var failedCount = 0
            var migratedCount = 0
            var networkCallsMade = 0

            entities.forEachIndexed { index, entity ->
                val rawRule = runCatching { json.decodeFromString<AlertRule>(entity.ruleJson) }.getOrNull()
                    ?: return@forEachIndexed
                val rule = rawRule.copy(
                    name = "Alerta ${index + 1}",
                    createdAtMillis = rawRule.createdAtMillis.takeIf { it > 0L } ?: entity.createdAtMillis
                )

                // Self-heal legacy rules from engine v1: clear bogus unread offers and re-seed cleanly
                if (rule.engineVersion < CURRENT_ENGINE_VERSION) {
                    if (healLegacyRuleLocked(entity, rule)) {
                        migratedCount += 1
                    } else {
                        failedCount += 1
                    }
                    return@forEachIndexed
                }

                if (!rule.enabled) return@forEachIndexed

                if (networkCallsMade > 0) {
                    delay(RULE_CHECK_PACING_MS)
                }
                networkCallsMade += 1

                val cleanFilters = rule.filters.copy(ofertaNumero = "", pagina = 1)
                val page1 = jobsRepository.searchPrivateOffersIsolated(
                    filters = cleanFilters,
                    maxPages = 1
                ).getOrNull()

                if (page1 == null) {
                    failedCount += 1
                    return@forEachIndexed
                }

                val now = System.currentTimeMillis()
                val seenSet = rule.seenCodes.toHashSet()
                val baselineMillis = resolveBaselineMillis(
                    lastCheckedAt = rule.lastCheckedAt,
                    createdAtMillis = rule.createdAtMillis,
                    entityCreatedAtMillis = entity.createdAtMillis
                )

                val page1New = filterEligibleNewOffers(
                    offers = page1.offers,
                    seenSet = seenSet,
                    baselineMillis = baselineMillis,
                    nowMillis = now
                )

                // If every offer on page 1 is genuinely new and more pages exist, inspect page 2 too
                // so high-volume bursts (>5 new offers in one hour) are not missed.
                val finalPage = if (
                    page1.offers.isNotEmpty() &&
                    page1New.size == page1.offers.size &&
                    page1.totalPages > 1
                ) {
                    jobsRepository.searchPrivateOffersIsolated(
                        filters = cleanFilters,
                        maxPages = CHECK_MAX_PAGES
                    ).getOrNull() ?: page1
                } else {
                    page1
                }

                val newOffers = filterEligibleNewOffers(
                    offers = finalPage.offers,
                    seenSet = seenSet,
                    baselineMillis = baselineMillis,
                    nowMillis = now
                )

                // Absorb ALL fetched offer codes (including older ones that shifted up onto page 1)
                // into seenCodes so they are never re-evaluated as new again.
                val allFetchedKeys = finalPage.offers.map(::offerKey).filter(String::isNotBlank)
                val updatedSeen = (rule.seenCodes + allFetchedKeys)
                    .distinct()
                    .takeLast(MAX_SEEN_CODES)

                val mergedUnread = (newOffers + rule.unreadOffers)
                    .distinctBy(::offerKey)
                    .take(MAX_UNREAD_OFFERS)

                val updatedRule = rule.copy(
                    filters = cleanFilters,
                    seenCodes = updatedSeen,
                    unreadOffers = mergedUnread,
                    lastCheckedAt = now,
                    lastTotal = finalPage.totalRecords,
                    engineVersion = CURRENT_ENGINE_VERSION
                )
                alertRulesDao.upsert(entity.copy(ruleJson = json.encodeToString(updatedRule)))
                checkedCount += 1

                if (newOffers.isNotEmpty()) {
                    newlyMatched += updatedRule to newOffers
                }
            }

            AlertCheckSummary(
                matches = newlyMatched,
                checkedCount = checkedCount,
                failedCount = failedCount,
                migratedCount = migratedCount
            )
        }
    }

    private suspend fun healLegacyRuleLocked(entity: AlertRuleEntity, rule: AlertRule): Boolean {
        val cleanFilters = rule.filters.copy(ofertaNumero = "", pagina = 1)
        val fresh = jobsRepository.searchPrivateOffersIsolated(
            filters = cleanFilters,
            maxPages = SEED_MAX_PAGES
        ).getOrNull() ?: return false

        val now = System.currentTimeMillis()
        val seedCodes = fresh.offers
            .map(::offerKey)
            .filter(String::isNotBlank)
            .distinct()
            .takeLast(MAX_SEEN_CODES)

        val healed = rule.copy(
            filters = cleanFilters,
            seenCodes = seedCodes,
            unreadOffers = emptyList(),
            lastCheckedAt = now,
            lastTotal = fresh.totalRecords,
            createdAtMillis = rule.createdAtMillis.takeIf { it > 0L } ?: entity.createdAtMillis,
            engineVersion = CURRENT_ENGINE_VERSION
        )
        alertRulesDao.upsert(entity.copy(ruleJson = json.encodeToString(healed)))
        return true
    }

    companion object {
        const val CURRENT_ENGINE_VERSION = 2
        const val SEED_MAX_PAGES = 3
        const val CHECK_MAX_PAGES = 2
        private const val MAX_SEEN_CODES = 300
        private const val MAX_UNREAD_OFFERS = 30
        private const val ONE_DAY_MILLIS = 86_400_000L
        private const val RULE_CHECK_PACING_MS = 350L

        fun offerKey(offer: OfferSummary): String =
            offer.code.ifBlank { "${offer.company}:${offer.title}" }.trim()

        fun resolveBaselineMillis(
            lastCheckedAt: Long?,
            createdAtMillis: Long,
            entityCreatedAtMillis: Long
        ): Long {
            return lastCheckedAt?.takeIf { it > 0L }
                ?: createdAtMillis.takeIf { it > 0L }
                ?: entityCreatedAtMillis
        }

        /**
         * Determines whether an offer is genuinely new since `baselineMillis`.
         * Combines seen-code deduplication with a recency guard based on the portal's
         * `HACE: X DIAS` indicator (+1 day midnight/UTC-5 rounding tolerance) so older
         * offers shifting up from page 2/3 when newer listings close never trigger false alerts.
         */
        fun isOfferEligibleAsNew(
            offer: OfferSummary,
            seenSet: Set<String>,
            baselineMillis: Long,
            nowMillis: Long
        ): Boolean {
            val key = offerKey(offer)
            if (key.isBlank() || seenSet.contains(key)) return false

            val daysAgo = offer.daysAgo
            if (daysAgo != null && baselineMillis > 0L) {
                val elapsedDays = ((nowMillis - baselineMillis).coerceAtLeast(0L) / ONE_DAY_MILLIS).toInt()
                val maxAllowedDaysAgo = elapsedDays + 1
                if (daysAgo > maxAllowedDaysAgo) return false
            }
            return true
        }

        fun filterEligibleNewOffers(
            offers: List<OfferSummary>,
            seenSet: Set<String>,
            baselineMillis: Long,
            nowMillis: Long
        ): List<OfferSummary> = offers.filter { offer ->
            isOfferEligibleAsNew(
                offer = offer,
                seenSet = seenSet,
                baselineMillis = baselineMillis,
                nowMillis = nowMillis
            )
        }
    }
}
