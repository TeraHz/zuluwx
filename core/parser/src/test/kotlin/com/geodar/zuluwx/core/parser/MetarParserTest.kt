package com.geodar.zuluwx.core.parser

import com.geodar.zuluwx.core.parser.model.FlightCategory
import com.geodar.zuluwx.core.parser.model.MetarSlot
import com.geodar.zuluwx.core.parser.model.SkyCoverage
import com.geodar.zuluwx.core.parser.model.WeatherProductType
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class MetarParserTest {

    @Test
    fun `parses complete KJFK METAR with mixed fraction visibility, RVR, weather, and 13-slot strip`() {
        val raw = "METAR KJFK 161251Z 04016G24KT 010V080 1 3/4SM R04R/1800V3500FT -RA BR FEW008 BKN014 OVC025 M01/M03 A2985 RMK AO2 SLP108 T10111028"
        val parsed = MetarParser.parse(raw)

        assertThat(parsed.productType).isEqualTo(WeatherProductType.METAR)
        assertThat(parsed.station).isEqualTo("KJFK")
        assertThat(parsed.dayOfMonth).isEqualTo(16)
        assertThat(parsed.hourUtc).isEqualTo(12)
        assertThat(parsed.minuteUtc).isEqualTo(51)

        assertThat(parsed.wind).isNotNull()
        assertThat(parsed.wind!!.directionTrueDeg).isEqualTo(40)
        assertThat(parsed.wind!!.speedKt).isEqualTo(16)
        assertThat(parsed.wind!!.gustKt).isEqualTo(24)

        assertThat(parsed.variableWind).isNotNull()
        assertThat(parsed.variableWind!!.fromTrueDeg).isEqualTo(10)
        assertThat(parsed.variableWind!!.toTrueDeg).isEqualTo(80)

        assertThat(parsed.visibility).isNotNull()
        assertThat(parsed.visibility!!.raw).isEqualTo("1 3/4SM")
        assertThat(parsed.visibility!!.statuteMiles).isWithin(0.001).of(1.75)

        assertThat(parsed.rvrs).hasSize(1)
        assertThat(parsed.rvrs.first().runwayIdent).isEqualTo("04R")
        assertThat(parsed.rvrs.first().minFeet).isEqualTo(1800)
        assertThat(parsed.rvrs.first().maxFeet).isEqualTo(3500)

        assertThat(parsed.weather).hasSize(2)
        assertThat(parsed.weather[0].raw).isEqualTo("-RA")
        assertThat(parsed.weather[1].raw).isEqualTo("BR")

        val brToken = parsed.tokens.first { it.rawText == "BR" }
        assertThat(brToken.mnemonic).contains("Baby Rain")
        assertThat(brToken.plainMeaning.lowercase()).contains("mist")

        assertThat(parsed.skyLayers).hasSize(3)
        assertThat(parsed.skyLayers[0].coverage).isEqualTo(SkyCoverage.FEW)
        assertThat(parsed.skyLayers[0].altitudeFeetAgl).isEqualTo(800)
        assertThat(parsed.skyLayers[1].coverage).isEqualTo(SkyCoverage.BKN)
        assertThat(parsed.skyLayers[1].altitudeFeetAgl).isEqualTo(1400)

        assertThat(parsed.temperatureC).isEqualTo(-1)
        assertThat(parsed.dewpointC).isEqualTo(-3)
        assertThat(parsed.altimeterInHg).isWithin(0.001).of(29.85)

        // Vis 1.75 SM (< 3 SM, >= 1 SM) -> IFR, Ceiling 1,400 ft -> MVFR; worst wins -> IFR
        assertThat(parsed.flightCategory.category).isEqualTo(FlightCategory.IFR)
        assertThat(parsed.flightCategory.ceilingFeetAgl).isEqualTo(1400)

        // Verify 13-slot grammar strip ordering and omitted-slot reason on MODIFIER
        assertThat(parsed.slotStrip).hasSize(13)
        assertThat(parsed.slotStrip.map { it.slot }).containsExactlyElementsIn(MetarSlot.entries).inOrder()
        val modifierSlot = parsed.slotStrip.first { it.slot == MetarSlot.MODIFIER }
        assertThat(modifierSlot.isPresent).isFalse()
        assertThat(modifierSlot.explanation).contains("AUTO")
    }

    @Test
    fun `teaches FAA non-ceiling trap when FEW and SCT layers are below 1000 feet`() {
        val raw = "KJFK 161551Z AUTO 22008KT 10SM FEW006 SCT012 SCT025 18/11 A3012"
        val parsed = MetarParser.parse(raw)

        assertThat(parsed.productType).isEqualTo(WeatherProductType.METAR)
        assertThat(parsed.modifiers).contains("AUTO")
        assertThat(parsed.flightCategory.category).isEqualTo(FlightCategory.VFR)
        assertThat(parsed.flightCategory.ceilingFeetAgl).isNull()
        assertThat(parsed.flightCategory.examNote).contains("FEW")
        assertThat(parsed.flightCategory.examNote).contains("not a ceiling")
    }

    @Test
    fun `parses SPECI with M1_4SM, freezing rain, hail mnemonic, and VV002 indefinite ceiling as LIFR`() {
        val raw = "SPECI KORD 160915Z COR 00000KT M1/4SM +FZRA GR FG VV002 M02/M02 A2954"
        val parsed = MetarParser.parse(raw)

        assertThat(parsed.productType).isEqualTo(WeatherProductType.SPECI)
        assertThat(parsed.modifiers).contains("COR")
        assertThat(parsed.wind!!.isCalm).isTrue()
        assertThat(parsed.visibility!!.isLessThan).isTrue()
        assertThat(parsed.visibility!!.statuteMiles).isWithin(0.01).of(0.25)

        val grToken = parsed.tokens.first { it.rawText == "GR" }
        assertThat(grToken.mnemonic).contains("GRavel")

        assertThat(parsed.skyLayers.single().coverage).isEqualTo(SkyCoverage.VV)
        assertThat(parsed.skyLayers.single().altitudeFeetAgl).isEqualTo(200)
        assertThat(parsed.flightCategory.category).isEqualTo(FlightCategory.LIFR)
        assertThat(parsed.flightCategory.ceilingFeetAgl).isEqualTo(200)
    }

    @Test
    fun `parses international METAR with MPS wind, CAVOK, and QNH hectopascals`() {
        val raw = "METAR EGLL 161220Z 25008MPS CAVOK 14/07 Q1013"
        val parsed = MetarParser.parse(raw)

        assertThat(parsed.station).isEqualTo("EGLL")
        assertThat(parsed.wind!!.originalUnit).isEqualTo("MPS")
        assertThat(parsed.wind!!.originalSpeed).isEqualTo(8)
        assertThat(parsed.wind!!.speedKt).isEqualTo(16)
        assertThat(parsed.visibility!!.isCavok).isTrue()
        assertThat(parsed.altimeterHpa).isEqualTo(1013)
        assertThat(parsed.altimeterInHg).isWithin(0.02).of(29.91)
        assertThat(parsed.flightCategory.category).isEqualTo(FlightCategory.VFR)
    }

    @ParameterizedTest
    @CsvSource(
        "10SM, BKN035, VFR",
        "6SM, BKN030, MVFR",
        "5SM, CLR, MVFR",
        "3SM, BKN010, MVFR",
        "2SM, CLR, IFR",
        "10SM, OVC009, IFR",
        "1SM, BKN005, IFR",
        "1/2SM, CLR, LIFR",
        "10SM, OVC004, LIFR",
        "10SM, VV003, LIFR",
    )
    fun `evaluates FAA flight category threshold boundaries accurately`(
        visToken: String,
        skyToken: String,
        expectedCategory: FlightCategory,
    ) {
        val raw = "METAR KJFK 161200Z 18010KT $visToken $skyToken 15/10 A2992"
        val parsed = MetarParser.parse(raw)
        assertThat(parsed.flightCategory.category).isEqualTo(expectedCategory)
    }

    @Test
    fun `handles malformed or empty strings gracefully without crashing`() {
        val empty = MetarParser.parse("   ")
        assertThat(empty.flightCategory.category).isEqualTo(FlightCategory.UNKNOWN)
        assertThat(empty.slotStrip).hasSize(13)

        val messy = MetarParser.parse("METAR ??? BAD_TOKEN $$$ //// 99999999")
        assertThat(messy.tokens).isNotEmpty()
        assertThat(messy.unrecognizedTokens).isNotEmpty()
    }
}
