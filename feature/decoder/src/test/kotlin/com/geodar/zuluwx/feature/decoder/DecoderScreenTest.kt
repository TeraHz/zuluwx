package com.geodar.zuluwx.feature.decoder

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h915dp")
class DecoderScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun decodesTappedTokensWithStepByStepMath_andExpandsCollapsible13SlotStructure() {
        var raw by mutableStateOf("METAR KJFK 161251Z 04016KT 2SM BR BKN014 M01/M03 A2985 RMK AO2 SLP148")

        composeRule.setContent {
            MaterialTheme {
                DecoderScreen(
                    rawInput = raw,
                    onRawInputChange = { raw = it },
                )
            }
        }

        // Tap BR -> shows Mist meaning and Baby Rain mnemonic
        composeRule.onNodeWithText("BR").performClick()
        composeRule.onNodeWithText("Baby Rain", substring = true).assertIsDisplayed()

        // Tap SLP148 -> shows step-by-step math to 1014.8 hPa
        composeRule.onNodeWithText("SLP148").performClick()
        composeRule.onAllNodesWithText("1014.8 hPa", substring = true).onFirst().assertIsDisplayed()

        // Expand collapsible 13-slot report structure -> tap omitted Modifier slot to see why it was omitted
        composeRule.onNodeWithText("Report Structure (13 Slots)", substring = true).performClick()
        composeRule.onNodeWithText("4. Modifier", substring = true).performClick()
        composeRule.onNodeWithText("neither AUTO nor COR", substring = true).assertIsDisplayed()
    }
}
