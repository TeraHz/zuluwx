package com.geodar.zuluwx.core.parser

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class MetarRemarksTest {

    @ParameterizedTest
    @CsvSource(
        "SLP499, 1049.9",
        "SLP500, 950.0",
        "SLP148, 1014.8",
        "SLP982, 998.2",
        "SLP000, 1000.0",
    )
    fun `decodes SLPxxx boundary rule and produces step-by-step arithmetic`(
        slpToken: String,
        expectedHpa: Double,
    ) {
        val parsed = MetarParser.parse("METAR KJFK 161251Z 18010KT 10SM CLR 15/08 A2992 RMK AO2 $slpToken")
        assertThat(parsed.seaLevelPressureHpa).isWithin(0.01).of(expectedHpa)

        val token = parsed.remarkTokens.first { it.rawText == slpToken }
        assertThat(token.mathSteps).isNotEmpty()
        assertThat(token.mathSteps.joinToString(" ")).contains(expectedHpa.toString())
    }

    @Test
    fun `decodes AO1 vs AO2, exact 0_1C temperatures, 6hr_24hr extremes, pressure tendency, and maintenance dollar`() {
        val raw = "METAR KORD 161151Z 29014KT 10SM BKN040 M04/M09 A3008 RMK AO2 SLP198 T10441089 10022 21061 400561078 53018 $"
        val parsed = MetarParser.parse(raw)

        assertThat(parsed.stationAutomationType).isEqualTo("AO2")
        assertThat(parsed.exactTemperatureC).isWithin(0.01).of(-4.4)
        assertThat(parsed.exactDewpointC).isWithin(0.01).of(-8.9)
        assertThat(parsed.maintenanceNeeded).isTrue()

        val ao2 = parsed.remarkTokens.first { it.rawText == "AO2" }
        assertThat(ao2.plainMeaning.lowercase()).contains("precipitation discriminator")

        val exactT = parsed.remarkTokens.first { it.rawText == "T10441089" }
        assertThat(exactT.mathSteps.joinToString(" ")).contains("-4.4")
        assertThat(exactT.mathSteps.joinToString(" ")).contains("-8.9")

        val max6 = parsed.remarkTokens.first { it.rawText == "10022" }
        assertThat(max6.plainMeaning).contains("2.2")

        val min6 = parsed.remarkTokens.first { it.rawText == "21061" }
        assertThat(min6.plainMeaning).contains("-6.1")

        val maxMin24 = parsed.remarkTokens.first { it.rawText == "400561078" }
        assertThat(maxMin24.plainMeaning).contains("5.6")
        assertThat(maxMin24.plainMeaning).contains("-7.8")

        val tendency = parsed.remarkTokens.first { it.rawText == "53018" }
        assertThat(tendency.plainMeaning).contains("1.8")

        val dollar = parsed.remarkTokens.first { it.rawText == "$" }
        assertThat(dollar.isAlert).isTrue()
        assertThat(dollar.plainMeaning.lowercase()).contains("maintenance")
    }

    @Test
    fun `decodes peak wind, wind shift FROPA, precip begin_end, rapid pressure, vis, ceiling, lightning, lenticulars, precip_snow, and sensor flags`() {
        val raw = "SPECI KDEN 162135Z 31022G34KT 2SM +TSRA BR BKN015CB OVC035 12/10 A2968 " +
            "RMK AO1 PK WND 32038/2122 WSHFT 2115 FROPA TWR VIS 1 1/2 SFC VIS 2 VIS 1V3 " +
            "CIG 012V018 PRESFR TSB10E32RAB18 FRQ LTGICCG DSNT W-NW VIRGA SW ACSL S-SW " +
            "GR 3/4 P0042 60085 70110 4/003 SLPNO RVRNO PWINO FZRANO TSNO"
        val parsed = MetarParser.parse(raw)

        assertThat(parsed.stationAutomationType).isEqualTo("AO1")
        val rmkTexts = parsed.remarkTokens.map { it.rawText }

        assertThat(rmkTexts).contains("PK WND 32038/2122")
        assertThat(rmkTexts).contains("WSHFT 2115 FROPA")
        assertThat(rmkTexts).contains("TWR VIS 1 1/2")
        assertThat(rmkTexts).contains("SFC VIS 2")
        assertThat(rmkTexts).contains("VIS 1V3")
        assertThat(rmkTexts).contains("CIG 012V018")
        assertThat(rmkTexts).contains("PRESFR")
        assertThat(rmkTexts).contains("TSB10E32RAB18")
        assertThat(rmkTexts).contains("SLPNO")
        assertThat(rmkTexts).contains("RVRNO")
        assertThat(rmkTexts).contains("PWINO")
        assertThat(rmkTexts).contains("FZRANO")
        assertThat(rmkTexts).contains("TSNO")

        val acsl = parsed.remarkTokens.first { it.rawText.startsWith("ACSL") }
        assertThat(acsl.plainMeaning.lowercase()).contains("standing lenticular")

        val hourlyPrecip = parsed.remarkTokens.first { it.rawText == "P0042" }
        assertThat(hourlyPrecip.plainMeaning).contains("0.42")

        val snowDepth = parsed.remarkTokens.first { it.rawText == "4/003" }
        assertThat(snowDepth.plainMeaning).contains("3")
    }
}
