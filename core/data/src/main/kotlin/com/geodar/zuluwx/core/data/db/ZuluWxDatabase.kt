package com.geodar.zuluwx.core.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_reports", primaryKeys = ["stationIcao", "productType"])
data class CachedReportEntity(
    val stationIcao: String,
    val productType: String,
    val rawText: String,
    val fetchedAtEpochMs: Long,
)

@Entity(tableName = "token_mastery", primaryKeys = ["tokenId"])
data class TokenMasteryEntity(
    val tokenId: String,
    val easinessFactor: Double,
    val intervalDays: Int,
    val repetitions: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val lastReviewedEpochMs: Long,
    val nextDueEpochMs: Long,
)

@Dao
interface ZuluWxDao {
    @Query("SELECT * FROM cached_reports WHERE stationIcao = :icao AND productType = :productType LIMIT 1")
    suspend fun getReport(icao: String, productType: String): CachedReportEntity?

    @Query("SELECT * FROM cached_reports WHERE stationIcao = :icao")
    fun observeStationReports(icao: String): Flow<List<CachedReportEntity>>

    @Query("SELECT * FROM cached_reports WHERE stationIcao IN (:icaos)")
    fun observeReportsForStations(icaos: List<String>): Flow<List<CachedReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReports(reports: List<CachedReportEntity>)

    @Query("SELECT * FROM token_mastery")
    fun observeAllMastery(): Flow<List<TokenMasteryEntity>>

    @Query("SELECT * FROM token_mastery")
    suspend fun getAllMastery(): List<TokenMasteryEntity>

    @Query("SELECT * FROM token_mastery WHERE tokenId = :tokenId LIMIT 1")
    suspend fun getMastery(tokenId: String): TokenMasteryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMastery(entity: TokenMasteryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllMastery(entities: List<TokenMasteryEntity>)

    @Query("DELETE FROM token_mastery")
    suspend fun clearMastery()
}

@Database(
    entities = [CachedReportEntity::class, TokenMasteryEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class ZuluWxDatabase : RoomDatabase() {
    abstract fun dao(): ZuluWxDao
}
