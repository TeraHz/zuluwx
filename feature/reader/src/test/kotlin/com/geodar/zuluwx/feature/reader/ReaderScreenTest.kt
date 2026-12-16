package com.geodar.zuluwx.feature.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.geodar.zuluwx.core.data.AirportCatalog
import com.geodar.zuluwx.core.data.model.StationBriefing
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class ReaderScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val kjfkBriefing = StationBriefing(
        stationIcao = "KJFK",
        airport = AirportCatalog.lookup("KJFK"),
        rawMetar = "METAR KJFK 161851Z 18013KT 10SM FEW055 22/11 A3014 RMK AO2 SLP206",
        rawTaf = "TAF KJFK 161730Z 1618/1724 18013KT P6SM FEW055 FM170200 24016G25KT 4SM -RA BKN015",
        metarFetchedAtEpochMs = 1_765_000_000_000L,
        tafFetchedAtEpochMs = 1_765_000_000_000L,
        isOfflineFallback = false,
    )

    @Test
    fun rendersSimplifiedMetarBriefing_progressiveTokenDecode_andOnDemandRunwayCompass() {
        composeRule.setContent {
            MaterialTheme {
                ReaderScreen(
                    briefings = listOf(kjfkBriefing),
                    selectedStationIcao = "KJFK",
                    homeStationIcao = "KJFK",
                    useZuluTime = true,
                    isRefreshing = false,
                    referenceInstant = Instant.parse("2026-12-16T19:00:00Z"),
                )
            }
        }

        // Station header + Flight Category pill visible immediately
        composeRule.onNodeWithText("John F. Kennedy International", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("VFR").assertIsDisplayed()

        // Tap SLP206 token in the raw METAR strip -> reveals inline plain-English decode card
        composeRule.onNodeWithText("SLP206").performClick()
        composeRule.onNodeWithText("1020.6 hPa", substring = true).assertIsDisplayed()

        // Tap Wind summary tile -> opens on-demand Runway Wind Compass
        composeRule.onNodeWithText("RWY", substring = true).performClick()
        composeRule.onNodeWithContentDescription("Runway wind compass").assertIsDisplayed()

        // Switch segmented tab to TAF -> shows forecast periods without cluttering METAR view
        composeRule.onNodeWithText("TAF").performClick()
        composeRule.onNodeWithText("FM170200", substring = true).assertIsDisplayed()
    }
}
