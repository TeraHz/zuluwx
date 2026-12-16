package com.geodar.zuluwx.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.geodar.zuluwx.core.data.db.ZuluWxDao
import com.geodar.zuluwx.core.data.model.AirportInfo
import com.geodar.zuluwx.core.data.model.NotableWeatherSpot
import com.geodar.zuluwx.core.data.model.StationBriefing
import com.geodar.zuluwx.core.data.model.TextScalePreset
import com.geodar.zuluwx.core.data.model.ThemeMode
import com.geodar.zuluwx.core.data.model.UserSettings
import com.geodar.zuluwx.core.parser.study.MasteryCardState
import com.geodar.zuluwx.core.parser.study.ReviewGrade
import kotlinx.coroutines.flow.Flow
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

object AirportCatalog {
    fun lookup(icao: String): AirportInfo {
        throw UnsupportedOperationException("AirportCatalog.lookup not yet implemented")
    }

    fun search(query: String, limit: Int = 20): List<AirportInfo> {
        throw UnsupportedOperationException("AirportCatalog.search not yet implemented")
    }
}

class NoaaAwcClient(
    private val okHttpClient: OkHttpClient,
    private val baseUrl: HttpUrl = "https://aviationweather.gov/api/data/".toHttpUrl(),
    private val userAgent: String = "ZuluWx/1.0.0 (+https://github.com/TeraHz/zuluwx)",
) {
    suspend fun fetchMetars(stations: List<String>): Map<String, String> {
        throw UnsupportedOperationException("fetchMetars not yet implemented")
    }

    suspend fun fetchTafs(stations: List<String>): Map<String, String> {
        throw UnsupportedOperationException("fetchTafs not yet implemented")
    }

    suspend fun fetchPirepsNear(stationIcao: String, distanceNm: Int = 100): List<String> {
        throw UnsupportedOperationException("fetchPirepsNear not yet implemented")
    }

    suspend fun fetchAdvisories(): List<String> {
        throw UnsupportedOperationException("fetchAdvisories not yet implemented")
    }
}

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<UserSettings>
        get() = throw UnsupportedOperationException("settings not yet implemented")

    suspend fun setHomeStation(icao: String) {
        throw UnsupportedOperationException("setHomeStation not yet implemented")
    }

    suspend fun toggleFavorite(icao: String) {
        throw UnsupportedOperationException("toggleFavorite not yet implemented")
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        throw UnsupportedOperationException("setThemeMode not yet implemented")
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        throw UnsupportedOperationException("setDynamicColorEnabled not yet implemented")
    }

    suspend fun setTextScale(preset: TextScalePreset) {
        throw UnsupportedOperationException("setTextScale not yet implemented")
    }

    suspend fun setUseZuluTime(useZulu: Boolean) {
        throw UnsupportedOperationException("setUseZuluTime not yet implemented")
    }

    suspend fun setWidgetRefreshMinutes(minutes: Int) {
        throw UnsupportedOperationException("setWidgetRefreshMinutes not yet implemented")
    }

    suspend fun replaceAll(newSettings: UserSettings) {
        throw UnsupportedOperationException("replaceAll not yet implemented")
    }
}

class ZuluWxRepository(
    private val dao: ZuluWxDao,
    private val noaaClient: NoaaAwcClient,
    private val preferences: UserPreferencesRepository,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val minRefreshIntervalMs: Long = 60_000L,
) {
    val settings: Flow<UserSettings>
        get() = preferences.settings

    val masteryMap: Flow<Map<String, MasteryCardState>>
        get() = throw UnsupportedOperationException("masteryMap not yet implemented")

    fun observeStationBriefing(icao: String): Flow<StationBriefing> {
        throw UnsupportedOperationException("observeStationBriefing not yet implemented")
    }

    fun observeFavoriteBriefings(): Flow<List<StationBriefing>> {
        throw UnsupportedOperationException("observeFavoriteBriefings not yet implemented")
    }

    suspend fun refreshStations(stations: List<String>, force: Boolean = false): Result<Unit> {
        throw UnsupportedOperationException("refreshStations not yet implemented")
    }

    suspend fun scanNotableWeather(sampleStations: List<String> = emptyList()): List<NotableWeatherSpot> {
        throw UnsupportedOperationException("scanNotableWeather not yet implemented")
    }

    suspend fun recordFlashcardReview(tokenId: String, grade: ReviewGrade) {
        throw UnsupportedOperationException("recordFlashcardReview not yet implemented")
    }

    suspend fun bookmarkTokenForStudy(tokenId: String) {
        throw UnsupportedOperationException("bookmarkTokenForStudy not yet implemented")
    }

    suspend fun exportBackupJson(): String {
        throw UnsupportedOperationException("exportBackupJson not yet implemented")
    }

    suspend fun importBackupJson(jsonString: String) {
        throw UnsupportedOperationException("importBackupJson not yet implemented")
    }
}
