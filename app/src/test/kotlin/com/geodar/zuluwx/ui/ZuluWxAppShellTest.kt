package com.geodar.zuluwx.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.geodar.zuluwx.core.data.ZuluWxDataGraph
import com.geodar.zuluwx.core.data.ZuluWxRepository
import com.geodar.zuluwx.core.data.model.TextScalePreset
import com.geodar.zuluwx.core.data.model.ThemeMode
import com.geodar.zuluwx.ui.theme.ZuluWxTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h915dp")
class ZuluWxAppShellTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var repository: ZuluWxRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        repository = ZuluWxDataGraph.createIsolatedRepository(context)
    }

    @Test
    fun themeAppliesPureWhite_pureBlackOled_andFontScaling() {
        var whiteBg: Color? = null
        var oledBg: Color? = null
        var scaledFont = 0f

        composeRule.setContent {
            ZuluWxTheme(themeMode = ThemeMode.LIGHT, textScale = TextScalePreset.DEFAULT) {
                whiteBg = MaterialTheme.colorScheme.background
            }
            ZuluWxTheme(themeMode = ThemeMode.OLED, textScale = TextScalePreset.EXTRA_LARGE) {
                oledBg = MaterialTheme.colorScheme.background
                scaledFont = LocalDensity.current.fontScale
            }
        }

        assertThat(whiteBg).isEqualTo(Color(0xFFFFFFFF))
        assertThat(oledBg).isEqualTo(Color(0xFF000000))
        assertThat(scaledFont).isWithin(0.02f).of(1.30f)
    }

    @Test
    fun appShellDefaultsToKjfk_navigatesAcross3Tabs_andOpensSettingsAppearanceControls() {
        composeRule.setContent {
            ZuluWxAppShell(repository = repository)
        }

        // Wait for async DataStore + Room Flow emission on cold JVM startup, then verify KJFK
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("KJFK · Home").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("KJFK · Home").assertIsDisplayed()
        composeRule.onNodeWithText("John F. Kennedy International", substring = true).assertIsDisplayed()

        // Navigate to Decode tab
        composeRule.onNodeWithText("Decode").performClick()
        composeRule.onNodeWithText("Paste any METAR, TAF, PIREP, Winds Aloft, or NOTAM", substring = true).assertIsDisplayed()

        // Navigate to Learn tab
        composeRule.onNodeWithText("Learn").performClick()
        composeRule.onNodeWithText("Study & Practice").assertIsDisplayed()

        // Open Settings from top bar -> verify White / Dark / OLED Black & Text Size controls
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("OLED Black").assertIsDisplayed()
        composeRule.onNodeWithText("Extra Large").assertIsDisplayed()
    }
}
