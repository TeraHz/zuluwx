package com.geodar.zuluwx.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.geodar.zuluwx.core.data.db.CachedReportEntity
import com.geodar.zuluwx.core.data.db.TokenMasteryEntity
import com.geodar.zuluwx.core.data.db.ZuluWxDao
import com.geodar.zuluwx.core.data.model.NotableWeatherCategory
import com.geodar.zuluwx.core.data.model.NotableWeatherSpot
import com.geodar.zuluwx.core.data.model.PortableBackupPayload
import com.geodar.zuluwx.core.data.model.StationBriefing
import com.geodar.zuluwx.core.data.model.TextScalePreset
import com.geodar.zuluwx.core.data.model.ThemeMode
import com.geodar.zuluwx.core.data.model.UserSettings
import com.geodar.zuluwx.core.parser.MetarParser
import com.geodar.zuluwx.core.parser.TafParser
import com.geodar.zuluwx.core.parser.model.FlightCategory
import com.geodar.zuluwx.core.parser.model.WeatherProductType
import com.geodar.zuluwx.core.parser.study.GoldenWeatherCorpus
import com.geodar.zuluwx.core.parser.study.MasteryCardState
import com.geodar.zuluwx.core.parser.study.ReviewGrade
import com.geodar.zuluwx.core.parser.study.StudyEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class NoaaAwcClient(
    private val okHttpClient: OkHttpClient,
    private val baseUrl: HttpUrl = "https://aviationweather.gov/api/data/".toHttpUrl(),
    private val userAgent: String = "ZuluWx/1.0.0 (+https://github.com/TeraHz/zuluwx)",
) {

    suspend fun fetchMetars(stations: List<String>): Map<String, String> = withContext(Dispatchers.IO) {
        val ids = stations.map(AirportCatalog::normalizeIcao).distinct().filter { it.isNotBlank() }
        if (ids.isEmpty()) return@withContext emptyMap()

        val url = baseUrl.newBuilder()
            .addPathSegment("metar")
            .addQueryParameter("ids", ids.joinToString(","))
            .addQueryParameter("format", "raw")
            .addQueryParameter("taf", "false")
            .build()

        val body = executeGet(url)
        val map = LinkedHashMap<String, String>()
        for (line in body.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val parsed = MetarParser.parse(trimmed)
            val stn = parsed.station
            if (stn != null && !map.containsKey(stn)) {
                map[stn] = trimmed
            }
        }
        map
    }

    suspend fun fetchTafs(stations: List<String>): Map<String, String> = withContext(Dispatchers.IO) {
        val ids = stations.map(AirportCatalog::normalizeIcao).distinct().filter { it.isNotBlank() }
        if (ids.isEmpty()) return@withContext emptyMap()

        val url = baseUrl.newBuilder()
            .addPathSegment("taf")
            .addQueryParameter("ids", ids.joinToString(","))
            .addQueryParameter("format", "raw")
            .build()

        val body = executeGet(url)
        val blocks = splitTafBlocks(body)
        val map = LinkedHashMap<String, String>()
        for (block in blocks) {
            val parsed = TafParser.parse(block)
            val stn = parsed.station
            if (stn != null && !map.containsKey(stn)) {
                map[stn] = block
            }
        }
        map
    }

    suspend fun fetchPirepsNear(stationIcao: String, distanceNm: Int = 100): List<String> = withContext(Dispatchers.IO) {
        val stn = AirportCatalog.normalizeIcao(stationIcao)
        val url = baseUrl.newBuilder()
            .addPathSegment("pirep")
            .addQueryParameter("id", stn)
            .addQueryParameter("distance", distanceNm.toString())
            .addQueryParameter("format", "raw")
            .build()

        executeGet(url).lines().map { it.trim() }.filter { it.isNotEmpty() }.take(12)
    }

    suspend fun fetchAdvisories(): List<String> = withContext(Dispatchers.IO) {
        val url = baseUrl.newBuilder()
            .addPathSegment("airsigmet")
            .addQueryParameter("format", "raw")
            .build()

        executeGet(url)
            .split(Regex("""\n\s*\n"""))
            .map { it.trim().replace(Regex("""\s+"""), " ") }
            .filter { it.isNotEmpty() }
            .take(15)
    }

    private fun executeGet(url: HttpUrl): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "text/plain")
            .get()
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("NOAA AWC HTTP ${response.code}")
            }
            return response.body?.string().orEmpty()
        }
    }

    private fun splitTafBlocks(rawBody: String): List<String> {
        val blocks = mutableListOf<StringBuilder>()
        for (rawLine in rawBody.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            val startsNewTaf = trimmed.startsWith("TAF ") ||
                (!rawLine.startsWith(" ") && !rawLine.startsWith("\t") && Regex("""^[A-Z]{4}\s+\d{6}Z""").containsMatchIn(trimmed))
            if (startsNewTaf || blocks.isEmpty()) {
                blocks += StringBuilder(trimmed)
            } else {
                blocks.last().append(' ').append(trimmed)
            }
        }
        return blocks.map { it.toString().trim() }.filter { it.isNotEmpty() }
    }
}

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val HOME_ICAO = stringPreferencesKey("home_station_icao")
        val FAVORITES_CSV = stringPreferencesKey("favorite_stations_csv")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val TEXT_SCALE = stringPreferencesKey("text_scale_preset")
        val USE_ZULU = booleanPreferencesKey("use_zulu_time")
        val WIDGET_REFRESH_MIN = intPreferencesKey("widget_refresh_minutes")
    }

    val settings: Flow<UserSettings> = dataStore.data.map { prefs ->
        val home = prefs[Keys.HOME_ICAO]?.let(AirportCatalog::normalizeIcao)
            ?.takeIf { it.isNotBlank() }
            ?: UserSettings.DEFAULT_HOME_ICAO
        val favRaw = prefs[Keys.FAVORITES_CSV]
        val favs = if (favRaw != null) {
            favRaw.split(",").map(AirportCatalog::normalizeIcao).filter { it.isNotBlank() }.distinct()
        } else {
            UserSettings.DEFAULT_FAVORITES
        }
        val orderedFavs = listOf(home) + favs.filter { it != home }
        val theme = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM
        val scale = prefs[Keys.TEXT_SCALE]?.let { runCatching { TextScalePreset.valueOf(it) }.getOrNull() }
            ?: TextScalePreset.DEFAULT

        UserSettings(
            homeStationIcao = home,
            favoriteStations = orderedFavs,
            themeMode = theme,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: false,
            textScale = scale,
            useZuluTime = prefs[Keys.USE_ZULU] ?: true,
            widgetRefreshMinutes = prefs[Keys.WIDGET_REFRESH_MIN] ?: 30,
        )
    }

    suspend fun setHomeStation(icao: String) {
        val norm = AirportCatalog.normalizeIcao(icao)
        if (norm.isBlank()) return
        dataStore.edit { prefs ->
            val currentFavs = prefs[Keys.FAVORITES_CSV]
                ?.split(",")
                ?.map(AirportCatalog::normalizeIcao)
                ?.filter { it.isNotBlank() }
                ?: UserSettings.DEFAULT_FAVORITES
            val updatedFavs = (listOf(norm) + currentFavs.filter { it != norm }).distinct()
            prefs[Keys.HOME_ICAO] = norm
            prefs[Keys.FAVORITES_CSV] = updatedFavs.joinToString(",")
        }
    }

    suspend fun toggleFavorite(icao: String) {
        val norm = AirportCatalog.normalizeIcao(icao)
        if (norm.isBlank()) return
        dataStore.edit { prefs ->
            val home = prefs[Keys.HOME_ICAO] ?: UserSettings.DEFAULT_HOME_ICAO
            val currentFavs = (prefs[Keys.FAVORITES_CSV]
                ?.split(",")
                ?.map(AirportCatalog::normalizeIcao)
                ?.filter { it.isNotBlank() }
                ?: UserSettings.DEFAULT_FAVORITES).toMutableList()
            if (norm == home) return@edit // Home station stays pinned until changed
            if (currentFavs.contains(norm)) {
                currentFavs.remove(norm)
            } else {
                currentFavs.add(norm)
            }
            prefs[Keys.FAVORITES_CSV] = (listOf(home) + currentFavs.filter { it != home }).distinct().joinToString(",")
        }
    }

    suspend fun addFavorite(icao: String) {
        val norm = AirportCatalog.normalizeIcao(icao)
        if (norm.isBlank()) return
        dataStore.edit { prefs ->
            val home = prefs[Keys.HOME_ICAO] ?: UserSettings.DEFAULT_HOME_ICAO
            val currentFavs = prefs[Keys.FAVORITES_CSV]
                ?.split(",")
                ?.map(AirportCatalog::normalizeIcao)
                ?.filter { it.isNotBlank() }
                ?: UserSettings.DEFAULT_FAVORITES
            val next = (listOf(home) + currentFavs.filter { it != home } + norm).distinct()
            prefs[Keys.FAVORITES_CSV] = next.joinToString(",")
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setTextScale(preset: TextScalePreset) {
        dataStore.edit { it[Keys.TEXT_SCALE] = preset.name }
    }

    suspend fun setUseZuluTime(useZulu: Boolean) {
        dataStore.edit { it[Keys.USE_ZULU] = useZulu }
    }

    suspend fun setWidgetRefreshMinutes(minutes: Int) {
        dataStore.edit { it[Keys.WIDGET_REFRESH_MIN] = minutes }
    }

    suspend fun replaceAll(newSettings: UserSettings) {
        val home = AirportCatalog.normalizeIcao(newSettings.homeStationIcao).ifBlank { UserSettings.DEFAULT_HOME_ICAO }
        val favs = (listOf(home) + newSettings.favoriteStations.map(AirportCatalog::normalizeIcao).filter { it.isNotBlank() && it != home }).distinct()
        dataStore.edit { prefs ->
            prefs[Keys.HOME_ICAO] = home
            prefs[Keys.FAVORITES_CSV] = favs.joinToString(",")
            prefs[Keys.THEME_MODE] = newSettings.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = newSettings.dynamicColorEnabled
            prefs[Keys.TEXT_SCALE] = newSettings.textScale.name
            prefs[Keys.USE_ZULU] = newSettings.useZuluTime
            prefs[Keys.WIDGET_REFRESH_MIN] = newSettings.widgetRefreshMinutes
        }
    }
}

class ZuluWxRepository(
    private val dao: ZuluWxDao,
    private val noaaClient: NoaaAwcClient,
    private val preferences: UserPreferencesRepository,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val minRefreshIntervalMs: Long = 60_000L,
) {
    private val lastFetchAttemptByStation = ConcurrentHashMap<String, Long>()

    private val backupJsonFormat = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val offlineMetarByStation: Map<String, String> by lazy {
        val map = LinkedHashMap<String, String>()
        for (entry in GoldenWeatherCorpus.ALL) {
            if (entry.productType == WeatherProductType.METAR || entry.productType == WeatherProductType.SPECI) {
                val stn = MetarParser.parse(entry.rawText).station
                if (stn != null && !map.containsKey(stn)) {
                    map[stn] = entry.rawText
                }
            }
        }
        map
    }

    private val offlineTafByStation: Map<String, String> by lazy {
        val map = LinkedHashMap<String, String>()
        for (entry in GoldenWeatherCorpus.ALL) {
            if (entry.productType == WeatherProductType.TAF) {
                val stn = TafParser.parse(entry.rawText).station
                if (stn != null && !map.containsKey(stn)) {
                    map[stn] = entry.rawText
                }
            }
        }
        map
    }

    val settings: Flow<UserSettings> = preferences.settings

    val preferencesRepository: UserPreferencesRepository
        get() = preferences

    val masteryMap: Flow<Map<String, MasteryCardState>> = dao.observeAllMastery().map { list ->
        list.associate { entity -> entity.tokenId to entity.toDomain() }
    }

    fun observeStationBriefing(icao: String): Flow<StationBriefing> {
        val norm = AirportCatalog.normalizeIcao(icao)
        return dao.observeStationReports(norm).map { entities ->
            buildBriefing(norm, entities)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeFavoriteBriefings(): Flow<List<StationBriefing>> {
        return settings.flatMapLatest { userSettings ->
            val stations = userSettings.favoriteStations
            dao.observeReportsForStations(stations).map { entities ->
                val byStation = entities.groupBy { it.stationIcao }
                stations.map { stn ->
                    buildBriefing(stn, byStation[stn].orEmpty())
                }
            }
        }
    }

    suspend fun getSnapshotBriefing(icao: String): StationBriefing {
        val norm = AirportCatalog.normalizeIcao(icao)
        val metar = dao.getReport(norm, "METAR")
        val taf = dao.getReport(norm, "TAF")
        return buildBriefing(norm, listOfNotNull(metar, taf))
    }

    suspend fun refreshStations(stations: List<String>, force: Boolean = false): Result<Unit> {
        val now = clockMs()
        val normalized = stations.map(AirportCatalog::normalizeIcao).filter { it.isNotBlank() }.distinct()
        val dueStations = if (force) {
            normalized
        } else {
            normalized.filter { stn ->
                val last = lastFetchAttemptByStation[stn] ?: 0L
                now - last >= minRefreshIntervalMs
            }
        }
        if (dueStations.isEmpty()) return Result.success(Unit)

        return runCatching {
            dueStations.forEach { lastFetchAttemptByStation[it] = now }
            val metars = noaaClient.fetchMetars(dueStations)
            val tafs = runCatching { noaaClient.fetchTafs(dueStations) }.getOrDefault(emptyMap())

            val entities = buildList {
                for ((stn, raw) in metars) {
                    add(CachedReportEntity(stationIcao = stn, productType = "METAR", rawText = raw, fetchedAtEpochMs = now))
                }
                for ((stn, raw) in tafs) {
                    add(CachedReportEntity(stationIcao = stn, productType = "TAF", rawText = raw, fetchedAtEpochMs = now))
                }
            }
            if (entities.isNotEmpty()) {
                dao.upsertReports(entities)
            }
        }.onFailure {
            // Allow immediate retry if the network request failed
            dueStations.forEach { lastFetchAttemptByStation.remove(it) }
        }
    }

    suspend fun fetchLivePireps(stationIcao: String): List<String> {
        return runCatching { noaaClient.fetchPirepsNear(stationIcao) }
            .getOrElse {
                GoldenWeatherCorpus.ALL
                    .filter { it.productType == WeatherProductType.PIREP }
                    .take(6)
                    .map { it.rawText }
            }
    }

    suspend fun fetchLiveAdvisories(): List<String> {
        return runCatching { noaaClient.fetchAdvisories() }
            .getOrElse {
                GoldenWeatherCorpus.ALL
                    .filter {
                        it.productType in setOf(
                            WeatherProductType.AIRMET,
                            WeatherProductType.SIGMET,
                            WeatherProductType.CONVECTIVE_SIGMET,
                        )
                    }
                    .map { it.rawText }
            }
    }

    suspend fun scanNotableWeather(sampleStations: List<String> = DEFAULT_SCAN_STATIONS): List<NotableWeatherSpot> {
        val stationsToScan = sampleStations.ifEmpty { DEFAULT_SCAN_STATIONS }
        val liveMetars = runCatching { noaaClient.fetchMetars(stationsToScan).values.toList() }
            .getOrElse { emptyList() }
        val sourceReports = if (liveMetars.isNotEmpty()) {
            liveMetars
        } else {
            GoldenWeatherCorpus.ALL
                .filter { it.productType == WeatherProductType.METAR || it.productType == WeatherProductType.SPECI }
                .map { it.rawText }
        }

        val spots = mutableListOf<NotableWeatherSpot>()
        for (raw in sourceReports) {
            val parsed = MetarParser.parse(raw)
            val stn = parsed.station ?: continue
            val wxCodes = parsed.weather.flatMap { it.descriptors + it.phenomena }.toSet()

            when {
                "TS" in wxCodes || "SQ" in wxCodes || "FC" in wxCodes || "GR" in wxCodes -> {
                    spots += NotableWeatherSpot(
                        stationIcao = stn,
                        category = NotableWeatherCategory.THUNDERSTORMS,
                        highlightBadge = parsed.weather.joinToString(" ") { it.raw }.ifBlank { "TS" },
                        rawReport = raw,
                        productType = parsed.productType,
                    )
                }
                "FZ" in wxCodes || "PL" in wxCodes || "SN" in wxCodes || "GS" in wxCodes -> {
                    spots += NotableWeatherSpot(
                        stationIcao = stn,
                        category = NotableWeatherCategory.ICING_WINTER,
                        highlightBadge = parsed.weather.joinToString(" ") { it.raw }.ifBlank { "ICE" },
                        rawReport = raw,
                        productType = parsed.productType,
                    )
                }
                parsed.flightCategory.category == FlightCategory.LIFR -> {
                    spots += NotableWeatherSpot(
                        stationIcao = stn,
                        category = NotableWeatherCategory.LOW_IFR_FOG,
                        highlightBadge = "LIFR",
                        rawReport = raw,
                        productType = parsed.productType,
                    )
                }
                (parsed.wind?.gustKt ?: parsed.wind?.speedKt ?: 0) >= 25 -> {
                    spots += NotableWeatherSpot(
                        stationIcao = stn,
                        category = NotableWeatherCategory.STRONG_WINDS,
                        highlightBadge = parsed.wind?.raw ?: "WIND",
                        rawReport = raw,
                        productType = parsed.productType,
                    )
                }
                parsed.maintenanceNeeded || parsed.remarkTokens.size >= 6 -> {
                    spots += NotableWeatherSpot(
                        stationIcao = stn,
                        category = NotableWeatherCategory.RICH_REMARKS,
                        highlightBadge = if (parsed.maintenanceNeeded) "RMK $" else "RMK",
                        rawReport = raw,
                        productType = parsed.productType,
                    )
                }
            }
        }
        return spots
    }

    suspend fun recordFlashcardReview(tokenId: String, grade: ReviewGrade) {
        val now = clockMs()
        val prev = dao.getMastery(tokenId)?.toDomain()
        val next = StudyEngine.reviewCard(prev, tokenId, grade, now)
        dao.upsertMastery(next.toEntity())
    }

    suspend fun bookmarkTokenForStudy(tokenId: String) {
        val existing = dao.getMastery(tokenId)
        if (existing == null) {
            val now = clockMs()
            dao.upsertMastery(
                MasteryCardState(
                    tokenId = tokenId,
                    lastReviewedEpochMs = now,
                    nextDueEpochMs = now,
                ).toEntity()
            )
        } else {
            dao.upsertMastery(existing.copy(nextDueEpochMs = clockMs()))
        }
    }

    suspend fun exportBackupJson(): String {
        val currentSettings = settings.first()
        val mastery = dao.getAllMastery().map { it.toDomain() }
        val payload = PortableBackupPayload(
            schemaVersion = 1,
            exportedAtEpochMs = clockMs(),
            settings = currentSettings,
            mastery = mastery,
        )
        return backupJsonFormat.encodeToString(payload)
    }

    suspend fun importBackupJson(jsonString: String) {
        val payload = backupJsonFormat.decodeFromString<PortableBackupPayload>(jsonString)
        preferences.replaceAll(payload.settings)
        dao.clearMastery()
        if (payload.mastery.isNotEmpty()) {
            dao.upsertAllMastery(payload.mastery.map { it.toEntity() })
        }
    }

    private fun buildBriefing(icao: String, entities: List<CachedReportEntity>): StationBriefing {
        val cachedMetar = entities.firstOrNull { it.productType == "METAR" }
        val cachedTaf = entities.firstOrNull { it.productType == "TAF" }
        val airport = AirportCatalog.lookup(icao)

        return if (cachedMetar != null) {
            StationBriefing(
                stationIcao = icao,
                airport = airport,
                rawMetar = cachedMetar.rawText,
                rawTaf = cachedTaf?.rawText ?: offlineTafByStation[icao],
                metarFetchedAtEpochMs = cachedMetar.fetchedAtEpochMs,
                tafFetchedAtEpochMs = cachedTaf?.fetchedAtEpochMs,
                isOfflineFallback = false,
            )
        } else {
            StationBriefing(
                stationIcao = icao,
                airport = airport,
                rawMetar = offlineMetarByStation[icao],
                rawTaf = offlineTafByStation[icao],
                metarFetchedAtEpochMs = null,
                tafFetchedAtEpochMs = null,
                isOfflineFallback = true,
            )
        }
    }

    private fun TokenMasteryEntity.toDomain(): MasteryCardState = MasteryCardState(
        tokenId = tokenId,
        easinessFactor = easinessFactor,
        intervalDays = intervalDays,
        repetitions = repetitions,
        correctCount = correctCount,
        incorrectCount = incorrectCount,
        lastReviewedEpochMs = lastReviewedEpochMs,
        nextDueEpochMs = nextDueEpochMs,
    )

    private fun MasteryCardState.toEntity(): TokenMasteryEntity = TokenMasteryEntity(
        tokenId = tokenId,
        easinessFactor = easinessFactor,
        intervalDays = intervalDays,
        repetitions = repetitions,
        correctCount = correctCount,
        incorrectCount = incorrectCount,
        lastReviewedEpochMs = lastReviewedEpochMs,
        nextDueEpochMs = nextDueEpochMs,
    )

    companion object {
        val DEFAULT_SCAN_STATIONS = listOf(
            "KJFK", "KBOS", "KORD", "KATL", "KMIA", "KDFW", "KDEN", "KSLC",
            "KPHX", "KLAS", "KLAX", "KSFO", "KPDX", "KSEA", "KMSP", "KBUF",
            "KMEM", "KICT", "PANC", "PHNL",
        )
    }
}
