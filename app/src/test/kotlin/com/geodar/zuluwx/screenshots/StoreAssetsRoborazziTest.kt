package com.geodar.zuluwx.screenshots

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.geodar.zuluwx.core.data.AirportCatalog
import com.geodar.zuluwx.core.data.model.StationBriefing
import com.geodar.zuluwx.core.data.model.TextScalePreset
import com.geodar.zuluwx.core.data.model.ThemeMode
import com.geodar.zuluwx.core.data.model.UserSettings
import com.geodar.zuluwx.core.parser.study.StudyEngine
import com.geodar.zuluwx.feature.decoder.DecoderScreen
import com.geodar.zuluwx.feature.reader.ReaderScreen
import com.geodar.zuluwx.feature.trainer.TrainerScreen
import com.geodar.zuluwx.ui.SettingsScreen
import com.geodar.zuluwx.ui.theme.ZuluWxTheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoreAssetsRoborazziTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val rootDir: File
        get() = File(System.getProperty("zuluwx.rootDir") ?: ".").canonicalFile

    private val screenshotsDir: File
        get() = File(rootDir, "docs/assets/screenshots").apply { mkdirs() }

    private val storeListingDir: File
        get() = File(rootDir, "assets/store_listing").apply { mkdirs() }

    private val sampleBriefings = listOf(
        StationBriefing(
            stationIcao = "KJFK",
            airport = AirportCatalog.lookup("KJFK"),
            rawMetar = "METAR KJFK 161851Z 18013KT 10SM FEW055 SCT250 22/11 A3014 RMK AO2 SLP206 T02220111",
            rawTaf = "TAF KJFK 161730Z 1618/1724 18013KT P6SM FEW055 FM170200 24016G25KT 4SM -RA BR BKN015 BECMG 1708/1710 29012KT P6SM NSW SCT035",
            metarFetchedAtEpochMs = 1_765_000_000_000L,
            tafFetchedAtEpochMs = 1_765_000_000_000L,
            isOfflineFallback = false,
        ),
        StationBriefing(
            stationIcao = "KORD",
            airport = AirportCatalog.lookup("KORD"),
            rawMetar = "METAR KORD 161851Z 31018G27KT 3SM -SN BR BKN014 OVC022 M03/M06 A2996 RMK AO2 SLP156",
            rawTaf = null,
            metarFetchedAtEpochMs = 1_765_000_000_000L,
            tafFetchedAtEpochMs = null,
            isOfflineFallback = false,
        ),
        StationBriefing(
            stationIcao = "KDEN",
            airport = AirportCatalog.lookup("KDEN"),
            rawMetar = "METAR KDEN 161853Z 27022G34KT 10SM FEW090 11/M08 A2974 RMK AO2 ACSL SW-NW",
            rawTaf = null,
            metarFetchedAtEpochMs = 1_765_000_000_000L,
            tafFetchedAtEpochMs = null,
            isOfflineFallback = false,
        ),
        StationBriefing(
            stationIcao = "KLAX",
            airport = AirportCatalog.lookup("KLAX"),
            rawMetar = "METAR KLAX 161853Z 25011KT 10SM FEW022 19/12 A3001 RMK AO2 SLP161",
            rawTaf = null,
            metarFetchedAtEpochMs = 1_765_000_000_000L,
            tafFetchedAtEpochMs = null,
            isOfflineFallback = false,
        ),
    )

    private fun captureIfRecording(out: File) {
        if (System.getProperty("zuluwx.recordAssets") == "true") {
            composeRule.onRoot().captureRoboImage(out)
            assertThat(out.exists()).isTrue()
        } else {
            composeRule.onRoot().assertExists()
        }
    }

    @Test
    @Config(qualifiers = "w512dp-h512dp-mdpi")
    fun capturePlayIcon512() {
        val out = File(storeListingDir, "icon_512x512.png")
        composeRule.setContent {
            ZuluWxBrandIconCanvas(modifier = Modifier.fillMaxSize())
        }
        captureIfRecording(out)
    }

    @Test
    @Config(qualifiers = "w1024dp-h500dp-mdpi")
    fun captureFeatureGraphic1024x500() {
        val out = File(storeListingDir, "feature_graphic_1024x500.png")
        composeRule.setContent {
            ZuluWxFeatureGraphicBanner()
        }
        captureIfRecording(out)
    }

    @Test
    @Config(qualifiers = "w405dp-h720dp-xxxhdpi")
    fun capturePhone01WeatherWhite() {
        val out = File(screenshotsDir, "01-weather-white.png")
        composeRule.setContent {
            ZuluWxTheme(themeMode = ThemeMode.LIGHT) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ReaderScreen(
                        briefings = sampleBriefings,
                        selectedStationIcao = "KJFK",
                        homeStationIcao = "KJFK",
                        useZuluTime = true,
                        isRefreshing = false,
                        referenceInstant = Instant.parse("2026-12-16T19:00:00Z"),
                    )
                }
            }
        }
        composeRule.onNodeWithText("SLP206").performClick()
        captureIfRecording(out)
    }

    @Test
    @Config(qualifiers = "w405dp-h720dp-xxxhdpi")
    fun capturePhone02WeatherDarkCompass() {
        val out = File(screenshotsDir, "02-weather-dark-compass.png")
        composeRule.setContent {
            ZuluWxTheme(themeMode = ThemeMode.DARK) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ReaderScreen(
                        briefings = sampleBriefings,
                        selectedStationIcao = "KORD",
                        homeStationIcao = "KJFK",
                        useZuluTime = true,
                        isRefreshing = false,
                        referenceInstant = Instant.parse("2026-12-16T19:00:00Z"),
                    )
                }
            }
        }
        composeRule.onNodeWithText("RWY", substring = true).performClick()
        captureIfRecording(out)
    }

    @Test
    @Config(qualifiers = "w405dp-h720dp-xxxhdpi")
    fun capturePhone03DecoderOled() {
        val out = File(screenshotsDir, "03-decoder-oled.png")
        composeRule.setContent {
            ZuluWxTheme(themeMode = ThemeMode.OLED) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    DecoderScreen(
                        rawInput = "METAR KJFK 161251Z 04016G24KT 1 3/4SM -RA BR BKN014 M01/M03 A2985 RMK AO2 SLP108 T10111028",
                        onRawInputChange = {},
                    )
                }
            }
        }
        composeRule.onNodeWithText("SLP108").performClick()
        composeRule.onNodeWithText("Report Structure (13 Slots)", substring = true).performClick()
        captureIfRecording(out)
    }

    @Test
    @Config(qualifiers = "w405dp-h720dp-xxxhdpi")
    fun capturePhone04TrainerDrills() {
        val out = File(screenshotsDir, "04-trainer-drills.png")
        composeRule.setContent {
            ZuluWxTheme(themeMode = ThemeMode.LIGHT) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TrainerScreen(
                        masteryMap = emptyMap(),
                        onReviewFlashcard = { _, _ -> },
                    )
                }
            }
        }
        composeRule.onNodeWithText("Exam Drills").performClick()
        val firstQ = StudyEngine.examQuestions.first()
        composeRule.onNodeWithText(firstQ.choices[firstQ.correctIndex]).performClick()
        captureIfRecording(out)
    }

    @Test
    @Config(qualifiers = "w405dp-h720dp-xxxhdpi")
    fun capturePhone05SettingsAppearance() {
        val out = File(screenshotsDir, "05-settings-appearance.png")
        composeRule.setContent {
            ZuluWxTheme(themeMode = ThemeMode.DARK, textScale = TextScalePreset.DEFAULT) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SettingsScreen(
                        settings = UserSettings(themeMode = ThemeMode.DARK),
                        versionName = "1.0.0",
                        onSetThemeMode = {},
                        onSetDynamicColor = {},
                        onSetTextScale = {},
                        onSetHomeStation = {},
                        onSetUseZuluTime = {},
                        onSetWidgetRefreshMinutes = {},
                        onExportBackup = {},
                        onImportBackup = {},
                        onCheckForUpdates = {},
                    )
                }
            }
        }
        captureIfRecording(out)
    }

    @Test
    @Config(qualifiers = "w1120dp-h630dp-xhdpi")
    fun captureTablet06SplitDark() {
        val out = File(screenshotsDir, "06-tablet-split-dark.png")
        composeRule.setContent {
            ZuluWxTheme(themeMode = ThemeMode.DARK) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ReaderScreen(
                        briefings = sampleBriefings,
                        selectedStationIcao = "KJFK",
                        homeStationIcao = "KJFK",
                        useZuluTime = true,
                        isRefreshing = false,
                        isExpandedWidth = true,
                        referenceInstant = Instant.parse("2026-12-16T19:00:00Z"),
                    )
                }
            }
        }
        composeRule.onNodeWithText("RWY", substring = true).performClick()
        captureIfRecording(out)
    }

    @Test
    @Config(qualifiers = "w1120dp-h630dp-xhdpi")
    fun captureTablet07TafWhite() {
        val out = File(screenshotsDir, "07-tablet-taf-white.png")
        composeRule.setContent {
            ZuluWxTheme(themeMode = ThemeMode.LIGHT) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ReaderScreen(
                        briefings = sampleBriefings,
                        selectedStationIcao = "KJFK",
                        homeStationIcao = "KJFK",
                        useZuluTime = true,
                        isRefreshing = false,
                        isExpandedWidth = true,
                        referenceInstant = Instant.parse("2026-12-16T19:00:00Z"),
                    )
                }
            }
        }
        composeRule.onNodeWithText("TAF").performClick()
        captureIfRecording(out)
    }
}

@Composable
private fun ZuluWxBrandIconCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.background(Color(0xFF0F172A))) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.34f

        // Outer compass circle
        drawCircle(
            color = Color(0xFF38BDF8),
            radius = radius,
            center = center,
            style = Stroke(width = size.minDimension * 0.042f),
        )

        // 4 cardinal ticks
        val tickOuter = radius * 1.16f
        val tickInner = radius * 0.94f
        val tickStroke = size.minDimension * 0.03f
        drawLine(Color(0xFF94A3B8), Offset(center.x, center.y - tickOuter), Offset(center.x, center.y - tickInner), tickStroke, StrokeCap.Round)
        drawLine(Color(0xFF94A3B8), Offset(center.x + tickOuter, center.y), Offset(center.x + tickInner, center.y), tickStroke, StrokeCap.Round)
        drawLine(Color(0xFF94A3B8), Offset(center.x, center.y + tickOuter), Offset(center.x, center.y + tickInner), tickStroke, StrokeCap.Round)
        drawLine(Color(0xFF94A3B8), Offset(center.x - tickOuter, center.y), Offset(center.x - tickInner, center.y), tickStroke, StrokeCap.Round)

        // Crisp 'Z' glyph
        val half = radius * 0.44f
        val zPath = Path().apply {
            moveTo(center.x - half, center.y - half)
            lineTo(center.x + half, center.y - half)
            lineTo(center.x - half, center.y + half)
            lineTo(center.x + half, center.y + half)
        }
        drawPath(
            path = zPath,
            color = Color(0xFFF8FAFC),
            style = Stroke(
                width = size.minDimension * 0.058f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // VFR emerald dot at NE
        drawCircle(
            color = Color(0xFF22C55E),
            radius = size.minDimension * 0.046f,
            center = Offset(center.x + radius * 0.71f, center.y - radius * 0.71f),
        )
    }
}

@Composable
private fun ZuluWxFeatureGraphicBanner() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .padding(horizontal = 56.dp, vertical = 44.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(44.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                border = BorderStroke(1.5.dp, Color(0xFF1E293B)),
                modifier = Modifier.size(168.dp),
            ) {
                ZuluWxBrandIconCanvas(modifier = Modifier.fillMaxSize())
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ZuluWx",
                    color = Color(0xFFF8FAFC),
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Calm Aviation Weather Reader, X-Ray Decoder & Pilot Study Tool",
                    color = Color(0xFF94A3B8),
                    fontSize = 21.sp,
                )
                Spacer(Modifier.height(20.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF162033),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                ) {
                    Text(
                        text = "METAR KJFK 161851Z 18013KT 10SM FEW055 22/11 A3014 RMK AO2 SLP206",
                        color = Color(0xFFE2E8F0),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("Zero Ads & Zero Telemetry", "White · Dark · OLED Black", "100% Offline Study Deck").forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF0C4A6E),
                        ) {
                            Text(
                                text = tag,
                                color = Color(0xFFE0F2FE),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
