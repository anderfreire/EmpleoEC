package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cache_entries")
data class CacheEntryEntity(
    @PrimaryKey val key: String,
    val payloadJson: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "code_map")
data class CodeMapEntity(
    @PrimaryKey val offerCode: String,
    val idOfeLab: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "saved_offers")
data class SavedOfferEntity(
    @PrimaryKey val codeOrKey: String,
    val offerJson: String,
    val savedAtMillis: Long
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val query: String,
    val searchedAtMillis: Long
)

@Entity(tableName = "alert_rules")
data class AlertRuleEntity(
    @PrimaryKey val id: String,
    val ruleJson: String,
    val createdAtMillis: Long
)
