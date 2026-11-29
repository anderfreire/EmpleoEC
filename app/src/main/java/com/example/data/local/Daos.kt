package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CacheDao {
    @Query("SELECT * FROM cache_entries WHERE `key` = :key LIMIT 1")
    suspend fun getByKey(key: String): CacheEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: CacheEntryEntity)

    @Query("DELETE FROM cache_entries")
    suspend fun clearAll()
}

@Dao
interface CodeMapDao {
    @Query("SELECT idOfeLab FROM code_map WHERE offerCode = :offerCode LIMIT 1")
    suspend fun getIdByCode(offerCode: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entry: CodeMapEntity)
}

@Dao
interface SavedOffersDao {
    @Query("SELECT * FROM saved_offers ORDER BY savedAtMillis DESC")
    fun observeAll(): Flow<List<SavedOfferEntity>>

    @Query("SELECT * FROM saved_offers WHERE codeOrKey = :key LIMIT 1")
    suspend fun getByKey(key: String): SavedOfferEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SavedOfferEntity)

    @Query("DELETE FROM saved_offers WHERE codeOrKey = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface RecentSearchesDao {
    @Query("SELECT `query` FROM recent_searches ORDER BY searchedAtMillis DESC LIMIT 8")
    fun observeRecent(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE `query` NOT IN (SELECT `query` FROM recent_searches ORDER BY searchedAtMillis DESC LIMIT 8)")
    suspend fun trimToMax()

    @Query("DELETE FROM recent_searches")
    suspend fun clearAll()
}

@Dao
interface AlertRulesDao {
    @Query("SELECT * FROM alert_rules ORDER BY createdAtMillis ASC")
    fun observeAll(): Flow<List<AlertRuleEntity>>

    @Query("SELECT * FROM alert_rules ORDER BY createdAtMillis ASC")
    suspend fun getAllOnce(): List<AlertRuleEntity>

    @Query("SELECT * FROM alert_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AlertRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AlertRuleEntity)

    @Query("DELETE FROM alert_rules WHERE id = :id")
    suspend fun deleteById(id: String)
}
