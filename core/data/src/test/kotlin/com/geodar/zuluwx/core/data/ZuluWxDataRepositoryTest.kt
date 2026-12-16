package com.geodar.zuluwx.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.geodar.zuluwx.core.data.db.ZuluWxDatabase
import com.geodar.zuluwx.core.data.model.NotableWeatherCategory
import com.geodar.zuluwx.core.data.model.TextScalePreset
import com.geodar.zuluwx.core.data.model.ThemeMode
import com.geodar.zuluwx.core.data.model.UserSettings
import com.geodar.zuluwx.core.parser.study.ReviewGrade
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class ZuluWxDataRepositoryTest {

    private lateinit var db: ZuluWxDatabase
    private lateinit var server: MockWebServer
    private lateinit var dsScope: CoroutineScope
    private lateinit var tempDir: File
    private lateinit var prefs: UserPreferencesRepository
    private lateinit var repository: ZuluWxRepository
    private var fakeNowMs: Long = 1_765_000_000_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ZuluWxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        server = MockWebServer()
        server.start()

        tempDir = File(context.cacheDir, "ds-${System.nanoTime()}").apply { mkdirs() }
        dsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = dsScope) {
            File(tempDir, "settings.preferences_pb")
        }
        prefs = UserPreferencesRepository(dataStore)
        val client = NoaaAwcClient(
            okHttpClient = OkHttpClient(),
            baseUrl = server.url("/api/data/"),
            userAgent = "ZuluWx/1.0.0 (+https://github.com/TeraHz/zuluwx)",
        )
        repository = ZuluWxRepository(
            dao = db.dao(),
            noaaClient = client,
            preferences = prefs,
            clockMs = { fakeNowMs },
            minRefreshIntervalMs = 60_000L,
        )
    }

    @After
    fun tearDown() {
        dsScope.cancel()
        server.shutdown()
        db.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun defaultHomeIsKjfk_andOfflineCatalogFindsAirportsWithRunways(): Unit = runBlocking {
        val initial = repository.settings.first()
        assertThat(initial.homeStationIcao).isEqualTo(UserSettings.DEFAULT_HOME_ICAO)
        assertThat(initial.homeStationIcao).isEqualTo("KJFK")

        val jfk = AirportCatalog.lookup("KJFK")
        assertThat(jfk.city).contains("New York")
        assertThat(jfk.runways.map { it.ident }).containsAtLeast("04L", "22R", "13L", "31R")

        val searchByIata = AirportCatalog.search("JFK")
        assertThat(searchByIata.first().icao).isEqualTo("KJFK")

        val searchDanbury = AirportCatalog.search("Danbury")
        assertThat(searchDanbury.map { it.icao }).contains("KDXR")

        // Any arbitrary valid 4-letter ICAO not in bundled list still resolves cleanly
        val custom = AirportCatalog.lookup("KZZZ")
        assertThat(custom.icao).isEqualTo("KZZZ")
    }

    @Test
    fun offlineFallbackWorksAtZeroMs_andNoaaRefreshCachesWithUserAgentAndRateLimit(): Unit = runBlocking {
        // Before any network fetch, KJFK immediately resolves from offline golden corpus
        val offlineBriefing = repository.observeStationBriefing("KJFK").first()
        assertThat(offlineBriefing.isOfflineFallback).isTrue()
        assertThat(offlineBriefing.rawMetar).contains("KJFK")

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("METAR KJFK 162051Z 22014KT 10SM FEW045 20/10 A3016 RMK AO2 SLP212")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("TAF KJFK 161730Z 1618/1724 22014KT P6SM FEW045")
        )

        val result = repository.refreshStations(listOf("KJFK"), force = false)
        assertThat(result.isSuccess).isTrue()
        assertThat(server.requestCount).isEqualTo(2)

        val firstReq = server.takeRequest()
        assertThat(firstReq.getHeader("User-Agent"))
            .isEqualTo("ZuluWx/1.0.0 (+https://github.com/TeraHz/zuluwx)")
        assertThat(firstReq.path).contains("metar")
        assertThat(firstReq.path).contains("KJFK")

        val cachedBriefing = repository.observeStationBriefing("KJFK").first()
        assertThat(cachedBriefing.isOfflineFallback).isFalse()
        assertThat(cachedBriefing.rawMetar).contains("162051Z")
        assertThat(cachedBriefing.rawTaf).contains("1618/1724")

        // Polite rate limit: immediate repeat refresh without force skips network call
        fakeNowMs += 10_000L
        repository.refreshStations(listOf("KJFK"), force = false)
        assertThat(server.requestCount).isEqualTo(2)
    }

    @Test
    fun scanNotableWeatherClassifiesLiveAndOfflinePhenomena(): Unit = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    METAR KATL 162052Z 29021G35KT 1 1/2SM +TSRA GR BKN018CB 21/19 A2991 RMK AO2
                    METAR KBOS 161354Z 05018G26KT 2SM -FZRA PL OVC007 M02/M03 A3004 RMK AO2
                    METAR KLAX 161153Z 24004KT 1/4SM FG VV002 13/13 A2998 RMK AO2
                    METAR KDEN 161953Z 27026G38KT 10SM FEW090 11/M08 A2974 RMK AO2 ACSL SW-NW $
                    """.trimIndent()
                )
        )

        val spots = repository.scanNotableWeather(listOf("KATL", "KBOS", "KLAX", "KDEN"))
        val categories = spots.map { it.category }.toSet()
        assertThat(categories).containsAtLeast(
            NotableWeatherCategory.THUNDERSTORMS,
            NotableWeatherCategory.ICING_WINTER,
            NotableWeatherCategory.LOW_IFR_FOG,
            NotableWeatherCategory.STRONG_WINDS,
        )
    }

    @Test
    fun preferencesAndMasteryRoundTripThroughPortableBackupJson(): Unit = runBlocking {
        prefs.setHomeStation("KDXR")
        prefs.toggleFavorite("KSFO")
        prefs.setThemeMode(ThemeMode.OLED)
        prefs.setTextScale(TextScalePreset.LARGE)
        prefs.setUseZuluTime(false)
        repository.recordFlashcardReview("WX:BR", ReviewGrade.GOOD)
        repository.recordFlashcardReview("RMK:SLP", ReviewGrade.AGAIN)

        val exportedJson = repository.exportBackupJson()
        assertThat(exportedJson).contains("\"KDXR\"")
        assertThat(exportedJson).contains("\"OLED\"")
        assertThat(exportedJson).contains("\"WX:BR\"")

        // Reset settings & mastery, then restore from exported JSON
        prefs.replaceAll(UserSettings())
        db.dao().clearMastery()
        assertThat(repository.settings.first().homeStationIcao).isEqualTo("KJFK")

        repository.importBackupJson(exportedJson)

        repository.settings.test {
            val restored = awaitItem()
            assertThat(restored.homeStationIcao).isEqualTo("KDXR")
            assertThat(restored.favoriteStations).contains("KSFO")
            assertThat(restored.themeMode).isEqualTo(ThemeMode.OLED)
            assertThat(restored.textScale).isEqualTo(TextScalePreset.LARGE)
            assertThat(restored.useZuluTime).isFalse()
            cancelAndIgnoreRemainingEvents()
        }

        val restoredMastery = repository.masteryMap.first()
        assertThat(restoredMastery).containsKey("WX:BR")
        assertThat(restoredMastery["WX:BR"]!!.correctCount).isEqualTo(1)
        assertThat(restoredMastery["RMK:SLP"]!!.incorrectCount).isEqualTo(1)
    }
}
