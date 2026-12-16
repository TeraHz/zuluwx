package com.geodar.zuluwx.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.geodar.zuluwx.core.data.NoaaAwcClient
import com.geodar.zuluwx.core.data.UserPreferencesRepository
import com.geodar.zuluwx.core.data.ZuluWxRepository
import com.geodar.zuluwx.core.data.db.ZuluWxDatabase
import com.geodar.zuluwx.core.data.model.TextScalePreset
import com.geodar.zuluwx.core.data.model.ThemeMode
import com.geodar.zuluwx.ui.theme.ZuluWxTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h915dp")
class ZuluWxAppShellTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: ZuluWxDatabase
    private lateinit var dsScope: CoroutineScope
    private lateinit var tempDir: File
    private lateinit var repository: ZuluWxRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ZuluWxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tempDir = File(context.cacheDir, "app-ds-${System.nanoTime()}").apply { mkdirs() }
        dsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = dsScope) {
            File(tempDir, "app.preferences_pb")
        }
        val prefs = UserPreferencesRepository(dataStore)
        repository = ZuluWxRepository(
            dao = db.dao(),
            noaaClient = NoaaAwcClient(OkHttpClient()),
            preferences = prefs,
        )
    }

    @After
    fun tearDown() {
        dsScope.cancel()
        db.close()
        tempDir.deleteRecursively()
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

        // Default launch renders KJFK immediately from offline fallback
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
