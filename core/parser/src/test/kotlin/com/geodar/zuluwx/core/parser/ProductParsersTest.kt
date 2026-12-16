package com.geodar.zuluwx.core.parser

import com.geodar.zuluwx.core.parser.model.FlightCategory
import com.geodar.zuluwx.core.parser.model.TafChangeType
import com.geodar.zuluwx.core.parser.model.WeatherProductType
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Instant
import java.time.ZoneId

class ProductParsersTest {

    @Test
    fun `parses TAF with AMD, FM total replacement, BECMG partial inheritance, TEMPO, PROB30, NSW, and LLWS`() {
        val raw = """
            TAF AMD KJFK 161130Z 1612/1718 18012KT P6SM SCT040 WS020/23045KT
            TEMPO 1614/1617 2SM -SHRA BKN015
            FM161800 24016G26KT 4SM -RA BR OVC008
            BECMG 1622/1624 P6SM NSW
            PROB30 1702/1706 1SM +TSRA OVC004CB
        """.trimIndent()

        val taf = TafParser.parse(raw)
        assertThat(taf.station).isEqualTo("KJFK")
        assertThat(taf.isAmended).isTrue()
        assertThat(taf.validFromDay).isEqualTo(16)
        assertThat(taf.validFromHourUtc).isEqualTo(12)
        assertThat(taf.validToDay).isEqualTo(17)
        assertThat(taf.validToHourUtc).isEqualTo(18)
        assertThat(taf.periods).hasSize(5)

        val initial = taf.periods[0]
        assertThat(initial.changeType).isEqualTo(TafChangeType.INITIAL)
        assertThat(initial.effectiveFlightCategory).isEqualTo(FlightCategory.VFR)
        assertThat(initial.windShear).isNotNull()
        assertThat(initial.windShear!!.heightFeetAgl).isEqualTo(2000)
        assertThat(initial.windShear!!.directionTrueDeg).isEqualTo(230)
        assertThat(initial.windShear!!.speedKt).isEqualTo(45)

        val tempo = taf.periods[1]
        assertThat(tempo.changeType).isEqualTo(TafChangeType.TEMPO)
        assertThat(tempo.effectiveFlightCategory).isEqualTo(FlightCategory.IFR)

        val fm = taf.periods[2]
        assertThat(fm.changeType).isEqualTo(TafChangeType.FM)
        assertThat(fm.startDay).isEqualTo(16)
        assertThat(fm.startHourUtc).isEqualTo(18)
        assertThat(fm.windShear).isNull() // FM completely replaces prior elements including WS
        assertThat(fm.effectiveFlightCategory).isEqualTo(FlightCategory.IFR)

        val becmg = taf.periods[3]
        assertThat(becmg.changeType).isEqualTo(TafChangeType.BECMG)
        assertThat(becmg.isNsw).isTrue()
        // BECMG changed vis to P6SM and weather to NSW, but OVC008 ceiling carries forward from FM161800 -> still IFR!
        assertThat(becmg.effectiveFlightCategory).isEqualTo(FlightCategory.IFR)

        val prob = taf.periods[4]
        assertThat(prob.changeType).isEqualTo(TafChangeType.PROB30)
        assertThat(prob.effectiveFlightCategory).isEqualTo(FlightCategory.LIFR)
    }

    @Test
    fun `formats TAF timeline window deterministically in both Zulu and local airport timezone`() {
        val ref = Instant.parse("2026-12-16T12:00:00Z")
        val zulu = TafParser.formatWindowLabel(
            referenceInstant = ref,
            fromDay = 16,
            fromHourUtc = 18,
            fromMinuteUtc = 0,
            toDay = 17,
            toHourUtc = 0,
            zoneId = ZoneId.of("America/New_York"),
            useZulu = true,
        )
        val nyLocal = TafParser.formatWindowLabel(
            referenceInstant = ref,
            fromDay = 16,
            fromHourUtc = 18,
            fromMinuteUtc = 0,
            toDay = 17,
            toHourUtc = 0,
            zoneId = ZoneId.of("America/New_York"),
            useZulu = false,
        )

        assertThat(zulu).contains("18:00Z")
        // 18:00Z in winter EST (UTC-5) = 13:00 local
        assertThat(nyLocal).contains("13:00")
    }

    @Test
    fun `parses urgent UUA PIREP slash fields with MSL cloud heights, turbulence, and icing`() {
        val raw = "KJFK UUA /OV JFK270015 /TM 1425 /FL085 /TP C172 /SK BKN035-TOP060/OVC080 /WX FV03SM -SN /TA M08 /WV 29035KT /TB MOD-SEV CAT 070-095 /IC MOD RIME 040-065 /RM DURC LLWS -15KT SFC-010"
        val pirep = PirepParser.parse(raw)

        assertThat(pirep.isUrgent).isTrue()
        assertThat(pirep.stationContext).isEqualTo("KJFK")
        assertThat(pirep.locationSummary).contains("15 NM")
        assertThat(pirep.locationSummary).contains("270")
        assertThat(pirep.altitudeFeetMsl).isEqualTo(8500)
        assertThat(pirep.aircraftType).isEqualTo("C172")
        assertThat(pirep.temperatureC).isEqualTo(-8)
        assertThat(pirep.turbulenceSummary!!.lowercase()).contains("clear-air")
        assertThat(pirep.icingSummary!!.lowercase()).contains("rime")
        assertThat(pirep.tokens.any { it.isAlert }).isTrue()
    }

    @ParameterizedTest
    @CsvSource(
        "9900, 3000, true, 0, 0, -999, true",
        "2818+04, 6000, false, 280, 18, 4, false",
        "3038-13, 12000, false, 300, 38, -13, false",
        "731960, 34000, false, 230, 119, -60, false",
        "869952, 39000, false, 360, 199, -52, false",
    )
    fun `decodes Winds Aloft groups including 9900, 51-86 high-wind rule, and implicit minus above 24000 ft`(
        group: String,
        altitudeFt: Int,
        expectLightVar: Boolean,
        expectDir: Int,
        expectSpd: Int,
        expectTempOrSentinel: Int,
        expectTempOmitted: Boolean,
    ) {
        val level = WindsAloftParser.decodeGroup(group, altitudeFt)
        assertThat(level.isLightAndVariable).isEqualTo(expectLightVar)
        assertThat(level.isTemperatureOmitted).isEqualTo(expectTempOmitted)
        if (!expectLightVar) {
            assertThat(level.directionTrueDeg).isEqualTo(expectDir)
            assertThat(level.speedKt).isEqualTo(expectSpd)
        }
        if (!expectTempOmitted) {
            assertThat(level.temperatureC).isEqualTo(expectTempOrSentinel)
        }
    }

    @Test
    fun `parses full FD Winds Aloft table row with station-elevation omissions`() {
        val raw = """
            FT  3000    6000      9000     12000    18000    24000    30000   34000   39000
            DEN                   2614+02  2824-05  2942-18  3058-31  790845  731956  742561
        """.trimIndent()

        val parsed = WindsAloftParser.parse(raw)
        assertThat(parsed.station).isEqualTo("DEN")
        assertThat(parsed.levels).hasSize(9)
        assertThat(parsed.levels[0].altitudeFeetMsl).isEqualTo(3000)
        assertThat(parsed.levels[0].isOmittedForElevation).isTrue()
        assertThat(parsed.levels[1].altitudeFeetMsl).isEqualTo(6000)
        assertThat(parsed.levels[1].isOmittedForElevation).isTrue()
        val fl340 = parsed.levels.first { it.altitudeFeetMsl == 34000 }
        assertThat(fl340.directionTrueDeg).isEqualTo(230)
        assertThat(fl340.speedKt).isEqualTo(119)
        assertThat(fl340.temperatureC).isEqualTo(-56)
    }

    @Test
    fun `parses NOTAM with 10-digit UTC validity windows and FAA contractions`() {
        val raw = "!JFK 12/145 JFK RWY 04R/22L CLSD WIP TWY B LGTD OBST OTS 2612161200-2612172000"
        val adv = AdvisoryParser.parse(raw)

        assertThat(adv.productType).isEqualTo(WeatherProductType.NOTAM)
        assertThat(adv.stationOrArea).isEqualTo("JFK")
        assertThat(adv.validFromUtc).isEqualTo("2026-12-16 12:00Z")
        assertThat(adv.validToUtc).isEqualTo("2026-12-17 20:00Z")
        assertThat(adv.tokens.map { it.rawText }).containsAtLeast("RWY", "CLSD", "WIP", "TWY", "LGTD", "OBST", "OTS")
    }

    @Test
    fun `parses AIRMET SIERRA, TANGO, ZULU, SIGMET, and Convective SIGMET with criteria`() {
        val sierra = AdvisoryParser.parse("WAUS41 KKCI 161445 BOSZ WA 161445 AIRMET SIERRA UPDT 2 FOR IFR AND MTN OBSCN VALID UNTIL 162100")
        assertThat(sierra.productType).isEqualTo(WeatherProductType.AIRMET)
        assertThat(sierra.subtypeLabel).contains("SIERRA")
        assertThat(sierra.criteriaNote.lowercase()).contains("mountain obscuration")

        val tango = AdvisoryParser.parse("AIRMET TANGO FOR TURB AND LLWS VALID UNTIL 162100 MOD TURB BLW 120")
        assertThat(tango.subtypeLabel).contains("TANGO")
        assertThat(tango.criteriaNote).contains("30 kt")

        val zulu = AdvisoryParser.parse("AIRMET ZULU FOR ICE AND FRZLVL VALID UNTIL 162100 MOD ICE BTN 040 AND 140")
        assertThat(zulu.subtypeLabel).contains("ZULU")
        assertThat(zulu.criteriaNote.lowercase()).contains("freezing level")

        val convSigmet = AdvisoryParser.parse("WSUS31 KKCI 161655 SIGE CONVECTIVE SIGMET 14E VALID UNTIL 1855Z NY NJ PA LINE SEV TS 35 NM WIDE MOV FROM 26040KT TOPS TO FL410")
        assertThat(convSigmet.productType).isEqualTo(WeatherProductType.CONVECTIVE_SIGMET)
        assertThat(convSigmet.isUrgentHazard).isTrue()

        val sigmet = AdvisoryParser.parse("WSUS01 KKCI 161500 SIGMET NOVEMBER 2 VALID UNTIL 161900 SEV TURB BTN FL280 AND FL380")
        assertThat(sigmet.productType).isEqualTo(WeatherProductType.SIGMET)
        assertThat(sigmet.isUrgentHazard).isTrue()
    }

    @Test
    fun `UniversalWeatherDecoder auto-detects every aviation product cleanly`() {
        assertThat(UniversalWeatherDecoder.decode("METAR KJFK 161251Z 18010KT 10SM CLR 15/05 A3000").productType)
            .isEqualTo(WeatherProductType.METAR)
        assertThat(UniversalWeatherDecoder.decode("SPECI KJFK 161310Z 28025G35KT 2SM +TSRA BKN012CB 16/14 A2982").productType)
            .isEqualTo(WeatherProductType.SPECI)
        assertThat(UniversalWeatherDecoder.decode("TAF KJFK 161130Z 1612/1718 18012KT P6SM SCT040").productType)
            .isEqualTo(WeatherProductType.TAF)
        assertThat(UniversalWeatherDecoder.decode("UUA /OV JFK /TM 1500 /FL060 /TP C172 /IC SEV CLR").productType)
            .isEqualTo(WeatherProductType.PIREP)
        assertThat(UniversalWeatherDecoder.decode("JFK 9900 2818+04 2927-03 3038-13 3052-27 731942 752454 761560").productType)
            .isEqualTo(WeatherProductType.WINDS_ALOFT)
        assertThat(UniversalWeatherDecoder.decode("!FDC 6/4321 JFK IAP ILS RWY 04R OTS 2612161200-2612201200").productType)
            .isEqualTo(WeatherProductType.NOTAM)
        assertThat(UniversalWeatherDecoder.decode("CONVECTIVE SIGMET 22C VALID UNTIL 1955Z").productType)
            .isEqualTo(WeatherProductType.CONVECTIVE_SIGMET)
    }
}
