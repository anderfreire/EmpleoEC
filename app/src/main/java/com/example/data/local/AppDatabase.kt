package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        CacheEntryEntity::class,
        CodeMapEntity::class,
        SavedOfferEntity::class,
        RecentSearchEntity::class,
        AlertRuleEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao
    abstract fun codeMapDao(): CodeMapDao
    abstract fun savedOffersDao(): SavedOffersDao
    abstract fun recentSearchesDao(): RecentSearchesDao
    abstract fun alertRulesDao(): AlertRulesDao
}
