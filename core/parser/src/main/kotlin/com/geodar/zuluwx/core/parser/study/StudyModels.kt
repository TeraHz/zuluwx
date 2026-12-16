package com.geodar.zuluwx.core.parser.study

import com.geodar.zuluwx.core.parser.model.WeatherProductType
import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.roundToInt

@Serializable
enum class ReviewGrade {
    AGAIN,
    HARD,
    GOOD,
    EASY,
}

@Serializable
data class MasteryCardState(
    val tokenId: String,
    val easinessFactor: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val lastReviewedEpochMs: Long = 0L,
    val nextDueEpochMs: Long = 0L,
)

@Serializable
data class FlashcardPrompt(
    val tokenId: String,
    val codeExample: String,
    val category: String,
    val question: String,
    val answer: String,
    val mnemonicOrRule: String? = null,
)

@Serializable
data class ExamQuestion(
    val id: String,
    val topic: String,
    val rawSnippet: String? = null,
    val prompt: String,
    val choices: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

@Serializable
data class CorpusEntry(
    val id: String,
    val title: String,
    val productType: WeatherProductType,
    val tags: List<String>,
    val rawText: String,
)

object StudyEngine {

    private const val DAY_MS = 86_400_000L
    private const val LAPSE_RETRY_MS = 10 * 60_000L

    val flashcards: List<FlashcardPrompt> = listOf(
        FlashcardPrompt("WX:BR", "BR", "METAR Weather", "What does BR stand for and what visibility range defines it?", "Mist — visibility 5/8 SM through 6 SM.", "BR = 'Baby Rain' (Mist, 5/8–6 SM); below 5/8 SM is FG (Fog)."),
        FlashcardPrompt("WX:FG", "FG", "METAR Weather", "When is FG (Fog) reported instead of BR (Mist)?", "When horizontal visibility is strictly less than 5/8 statute mile.", "FG < 5/8 SM; BR = 5/8 to 6 SM."),
        FlashcardPrompt("WX:GR", "GR", "METAR Weather", "What does GR indicate in a METAR or TAF?", "Hail with stones 1/4 inch (5 mm) or larger in diameter.", "GR = 'GRavel' (hail ≥ 1/4 in); GS = Small hail (< 1/4 in)."),
        FlashcardPrompt("WX:GS", "GS", "METAR Weather", "What does GS indicate in a METAR?", "Small hail or snow pellets less than 1/4 inch in diameter.", "GS = Small hail / snow pellets (French 'Gresil')."),
        FlashcardPrompt("WX:FU", "FU", "METAR Weather", "What obscuration does FU represent?", "Smoke.", "FU = Fume (Smoke)."),
        FlashcardPrompt("WX:HZ", "HZ", "METAR Weather", "What obscuration does HZ represent?", "Haze (fine dry particles suspended in stable air).", "Degrades slant-range visibility, especially flying into the sun."),
        FlashcardPrompt("WX:VA", "VA", "METAR Weather", "What critical hazard does VA represent?", "Volcanic Ash.", "Never enter volcanic ash — abrasive glass/ash causes engine failure."),
        FlashcardPrompt("WX:PL", "PL", "METAR Weather", "What does PL indicate and what does it warn of aloft?", "Ice pellets at the surface — warns of warmer air and freezing rain aloft.", "PL = Ice PeLlets (temperature inversion aloft)."),
        FlashcardPrompt("WX:FZ", "-FZRA", "METAR Weather", "What does the descriptor FZ mean in -FZRA or FZFG?", "Freezing (supercooled water droplets freezing on impact).", "Immediate structural airframe icing hazard."),
        FlashcardPrompt("WX:SQ", "SQ", "METAR Weather", "What defines a Squall (SQ)?", "A sudden wind speed jump of ≥ 16 kt reaching ≥ 22 kt for at least 1 minute.", "Often associated with convective gust fronts."),
        FlashcardPrompt("WX:FC", "+FC", "METAR Weather", "What is the difference between FC and +FC?", "FC is a funnel cloud aloft; +FC is a tornado or waterspout touching the surface.", "+FC = Tornado / Waterspout."),
        FlashcardPrompt("WX:VC", "VCSH", "METAR Weather", "What distance from the airport does VC (Vicinity) cover?", "5 to 10 statute miles from the airport reference point.", "On-station is < 5 SM; VC is 5–10 SM; DSNT is > 10 SM."),
        FlashcardPrompt("SKY:FEW_SCT", "FEW008 SCT015", "Ceilings & Categories", "Do FEW or SCT cloud layers ever count as an FAA ceiling?", "No. Only BKN (5/8–7/8), OVC (8/8), or VV (Vertical Visibility) establish a ceiling.", "FEW (1/8–2/8) and SCT (3/8–4/8) are never ceilings."),
        FlashcardPrompt("SKY:VV", "VV002", "Ceilings & Categories", "What does VV002 mean?", "Indefinite ceiling (vertical visibility) of 200 ft AGL into surface obscuration.", "002 × 100 = 200 ft AGL (triggers LIFR)."),
        FlashcardPrompt("SKY:CLR_SKC", "CLR vs SKC", "Ceilings & Categories", "How does CLR differ from SKC?", "CLR means automated sensor clear below 12,000 ft AGL; SKC means human observer sky clear at all levels.", "High clouds above 12,000 ft can still exist when CLR is reported."),
        FlashcardPrompt("CAT:THRESHOLDS", "VFR / MVFR / IFR / LIFR", "Ceilings & Categories", "What ceiling and visibility define MVFR?", "Ceiling 1,000 to 3,000 ft AGL inclusive, and/or visibility 3 to 5 SM inclusive.", "LIFR: <500 ft / <1 SM; IFR: 500–<1000 / 1–<3; MVFR: 1000–3000 / 3–5; VFR: >3000 & >5."),
        FlashcardPrompt("RMK:AO2", "AO1 vs AO2", "METAR Remarks", "What is the difference between AO1 and AO2?", "AO2 has a precipitation discriminator (distinguishes liquid vs frozen); AO1 does not.", "AO2 = differentiates 2 states of precip."),
        FlashcardPrompt("RMK:SLP", "SLP148 vs SLP982", "METAR Remarks", "How do you decode SLPxxx into hectopascals (mb)?", "If xxx < 500 prepend '10' (SLP148 → 1014.8 hPa); if xxx ≥ 500 prepend '9' (SLP982 → 998.2 hPa).", "< 500 → 10xx.x hPa; ≥ 500 → 9xx.x hPa."),
        FlashcardPrompt("RMK:EXACT_TEMP", "T00221017", "METAR Remarks", "How do you decode T00221017 in METAR remarks?", "Exact hourly temperature +2.2°C and dewpoint -1.7°C.", "Leading digit 0 = positive (+), 1 = negative (-), followed by tenths of °C."),
        FlashcardPrompt("RMK:PRESSURE_TENDENCY_5", "53018", "METAR Remarks", "What does remark group 53018 report?", "3-hour barometric pressure tendency: code 3 (decreasing/steady then increasing), net change 1.8 hPa.", "5appp: a = tendency shape (0–8), ppp = tenths of hPa."),
        FlashcardPrompt("RMK:MAINTENANCE_DOLLAR", "$", "METAR Remarks", "What does a trailing '$' at the end of a METAR signify?", "The automated ASOS weather station requires a maintenance check.", "Cross-check suspicious sensor values carefully."),
        FlashcardPrompt("RMK:ACSL", "ACSL SW-W", "METAR Remarks", "What hazard does ACSL (Altocumulus Standing Lenticular) indicate?", "Strong mountain-wave activity and likely severe rotor/mechanical turbulence.", "Standing lenticular clouds look smooth like lenses but conceal severe turbulence."),
        FlashcardPrompt("RMK:PK_WND", "PK WND 28034/1742", "METAR Remarks", "When is PK WND reported and what does 28034/1742 mean?", "Reported when peak wind exceeds 25 kt: 280° true at 34 kt recorded at 17:42Z.", "dddff(f)/(hh)mm UTC."),
        FlashcardPrompt("RMK:PRECIP_BEGIN_END", "RAB20E45", "METAR Remarks", "What does RAB20E45 mean in remarks?", "Rain began at 20 minutes past the hour and ended at 45 minutes past the hour.", "B = Began, E = Ended."),
        FlashcardPrompt("TAF:FM", "FM161800", "TAF Forecasts", "How does an FM (From) group affect earlier TAF conditions?", "Rapid (< 1 hr) and COMPLETE replacement — all earlier forecast groups are superseded.", "FM wipes the slate clean."),
        FlashcardPrompt("TAF:BECMG", "BECMG 1622/1624", "TAF Forecasts", "How does BECMG differ from FM in a TAF?", "Gradual change across the 2-hour window affecting ONLY the elements listed; unmentioned elements carry forward.", "BECMG updates only listed fields."),
        FlashcardPrompt("TAF:TEMPO", "TEMPO 1614/1617", "TAF Forecasts", "What duration rule defines TEMPO in a TAF?", "Temporary fluctuations lasting less than 1 hour at a time and less than half of the stated window.", "< 1 hr per occurrence and < 50% of the period."),
        FlashcardPrompt("TAF:LLWS", "WS020/23045KT", "TAF Forecasts", "What does WS020/23045KT mean in a TAF?", "Non-convective low-level wind shear at 2,000 ft AGL with wind 230° true at 45 kt.", "Height is hundreds of feet AGL."),
        FlashcardPrompt("PIREP:UUA", "UA vs UUA", "PIREPs", "What distinguishes UUA from UA in a PIREP?", "UUA is an Urgent PIREP (severe icing/turbulence, LLWS ≥ 10 kt, hail, volcanic ash); UA is Routine.", "UUA = Urgent."),
        FlashcardPrompt("PIREP:MSL_TRAP", "/FL085 /SK BKN035", "PIREPs", "Are cloud bases and tops in a PIREP reported in AGL or MSL?", "Always MSL (Mean Sea Level), because pilots read them directly off the cockpit altimeter.", "METAR/TAF clouds = AGL; PIREP clouds = MSL."),
        FlashcardPrompt("ALOFT:9900", "9900", "Winds Aloft", "What does 9900 mean in a Winds & Temperatures Aloft forecast?", "Light and variable wind (speed less than 5 knots).", "9900 = Light & variable (< 5 kt)."),
        FlashcardPrompt("ALOFT:HIGH_WIND_51_86", "731960", "Winds Aloft", "Decode Winds Aloft group 731960 at 34,000 ft MSL.", "Wind 230° true at 119 knots, temperature -60°C.", "dd = 51–86: subtract 50 from dd (73−50=23 → 230°), add 100 kt to speed (19+100=119 kt); temps >24,000 ft are always negative."),
        FlashcardPrompt("ALOFT:OMITTED_ELEVATION", "Elevation Omissions", "Winds Aloft", "When are winds and temperatures omitted from a Winds Aloft station row?", "Winds are omitted within 1,500 ft of station elevation; temps are omitted at 3,000 ft or within 2,500 ft of station elevation.", "1,500 ft wind buffer; 2,500 ft (and 3,000 ft level) temp buffer."),
        FlashcardPrompt("ADV:SIERRA_TANGO_ZULU", "SIERRA / TANGO / ZULU", "Advisories & NOTAMs", "What hazards do AIRMET Sierra, Tango, and Zulu cover?", "Sierra = IFR & Mountain Obscuration; Tango = Turbulence, Surface Winds ≥ 30 kt & LLWS; Zulu = Moderate Icing & Freezing Levels.", "S = Sky/Sight (IFR/Mtns), T = Turbulence, Z = Zero-degree Icing."),
        FlashcardPrompt("ADV:CONVECTIVE_SIGMET", "Convective SIGMET", "Advisories & NOTAMs", "What conditions trigger a Convective SIGMET and what does it automatically imply?", "Tornadoes, lines/embedded thunderstorms, gusts ≥ 50 kt, or hail ≥ 3/4 in. Automatically implies severe turbulence, severe icing, and LLWS.", "Valid up to 2 hours; applies to ALL aircraft."),
        FlashcardPrompt("NOTAM:VALIDITY", "2612161200-2612172000", "Advisories & NOTAMs", "How is a 10-digit NOTAM validity timestamp structured?", "YYMMDDHHMM in UTC (2-digit year, month, day, hour, minute).", "2612161200 = 2026-12-16 at 12:00 UTC."),
    )

    val examQuestions: List<ExamQuestion> = listOf(
        ExamQuestion(
            id = "PAR-01",
            topic = "Ceilings & Flight Categories",
            rawSnippet = "METAR KJFK 161551Z 21010KT 10SM FEW007 SCT014 BKN045 18/11 A3010",
            prompt = "Based on this METAR, what is the ceiling and flight category at KJFK?",
            choices = listOf(
                "700 ft AGL ceiling — IFR",
                "1,400 ft AGL ceiling — MVFR",
                "4,500 ft AGL ceiling — VFR",
                "No ceiling — MVFR",
            ),
            correctIndex = 2,
            explanation = "FEW and SCT layers never constitute a ceiling. The lowest BKN, OVC, or VV layer is BKN045 (4,500 ft AGL). Because ceiling > 3,000 ft and visibility > 5 SM, conditions are VFR.",
        ),
        ExamQuestion(
            id = "PAR-02",
            topic = "Sea-Level Pressure (RMK)",
            rawSnippet = "RMK AO2 SLP499 vs RMK AO2 SLP500",
            prompt = "How do SLP499 and SLP500 decode into hectopascals (millibars)?",
            choices = listOf(
                "SLP499 = 949.9 hPa; SLP500 = 1050.0 hPa",
                "SLP499 = 1049.9 hPa; SLP500 = 950.0 hPa",
                "SLP499 = 1004.9 hPa; SLP500 = 1005.0 hPa",
                "SLP499 = 994.9 hPa; SLP500 = 995.0 hPa",
            ),
            correctIndex = 1,
            explanation = "Values below 500 are prefixed with '10' (SLP499 → 1049.9 hPa); values 500 and above are prefixed with '9' (SLP500 → 950.0 hPa).",
        ),
        ExamQuestion(
            id = "PAR-03",
            topic = "Winds Aloft High-Wind Rule",
            rawSnippet = "34000 FT: 731960",
            prompt = "What wind and temperature are forecast at 34,000 ft MSL by the group 731960?",
            choices = listOf(
                "070° true at 31 kt, +60°C",
                "230° true at 119 kt, -60°C",
                "230° true at 19 kt, -60°C",
                "730° magnetic at 119 kt, +60°C",
            ),
            correctIndex = 1,
            explanation = "A direction code between 51 and 86 indicates wind ≥ 100 kt: subtract 50 from 73 (= 23 → 230° true) and add 100 to 19 (= 119 kt). Above 24,000 ft MSL, all temperatures are negative (-60°C).",
        ),
        ExamQuestion(
            id = "PAR-04",
            topic = "Winds Aloft Light & Variable",
            rawSnippet = "3000 FT: 9900",
            prompt = "What does the group 9900 indicate at 3,000 ft in a Winds Aloft forecast?",
            choices = listOf(
                "Wind from 090° at 90 knots",
                "Missing data due to sensor outage",
                "Light and variable wind at less than 5 knots",
                "Wind from 290° at 100 knots",
            ),
            correctIndex = 2,
            explanation = "The code 9900 always denotes light and variable winds (< 5 kt), and temperatures are never forecast at the 3,000 ft level.",
        ),
        ExamQuestion(
            id = "PAR-05",
            topic = "Winds Aloft Omissions",
            prompt = "Why would a station at 5,400 ft MSL omit wind data at 6,000 ft and temperature data at 6,000 ft?",
            choices = listOf(
                "Winds are omitted within 1,500 ft of station elevation; temps are omitted within 2,500 ft of station elevation",
                "Winds and temps are omitted below 10,000 ft west of 100°W longitude",
                "Automated stations only report winds above 9,000 ft MSL",
                "Winds are omitted whenever surface winds are calm",
            ),
            correctIndex = 0,
            explanation = "No winds are forecast within 1,500 ft of station elevation (5,400 + 1,500 = 6,900 ft), and no temperatures are forecast at 3,000 ft or within 2,500 ft of station elevation (5,400 + 2,500 = 7,900 ft).",
        ),
        ExamQuestion(
            id = "PAR-06",
            topic = "METAR Remarks (AO1 vs AO2)",
            rawSnippet = "RMK AO2",
            prompt = "What does AO2 in the Remarks section tell the pilot?",
            choices = listOf(
                "Two human weather observers are on duty",
                "Automated station equipped with a precipitation discriminator",
                "Automated station without a precipitation discriminator",
                "Altimeter setting was cross-checked by two barometers",
            ),
            correctIndex = 1,
            explanation = "AO2 denotes an automated station WITH a precipitation discriminator; AO1 denotes an automated station WITHOUT a precipitation discriminator.",
        ),
        ExamQuestion(
            id = "PAR-07",
            topic = "METAR Maintenance Indicator",
            rawSnippet = "METAR KORD 161151Z 29012KT 10SM CLR M02/M07 A3012 RMK AO2 SLP211 $",
            prompt = "What does the '$' symbol at the end of this METAR indicate?",
            choices = listOf(
                "Landing fees apply at this airport",
                "The automated weather station requires maintenance",
                "Report was corrected after transmission",
                "Sea-level pressure is rising rapidly",
            ),
            correctIndex = 1,
            explanation = "A trailing '$' indicates that the automated ASOS system has detected that a maintenance check is needed.",
        ),
        ExamQuestion(
            id = "PAR-08",
            topic = "Mist vs Fog Threshold",
            prompt = "At what visibility threshold does Mist (BR) transition to Fog (FG) in a METAR?",
            choices = listOf(
                "Below 3 statute miles",
                "Below 1 statute mile",
                "Strictly less than 5/8 statute mile",
                "Below 1/4 statute mile",
            ),
            correctIndex = 2,
            explanation = "BR (Mist) is reported when visibility is 5/8 SM up to 6 SM; FG (Fog) is reported when visibility drops below 5/8 SM.",
        ),
        ExamQuestion(
            id = "PAR-09",
            topic = "Exact 0.1°C Temperature Group",
            rawSnippet = "RMK T10111028",
            prompt = "What exact temperature and dewpoint are encoded by T10111028?",
            choices = listOf(
                "+10.1°C temperature, +10.2°C dewpoint",
                "-1.1°C temperature, -2.8°C dewpoint",
                "+1.1°C temperature, -2.8°C dewpoint",
                "-11.0°C temperature, -28.0°C dewpoint",
            ),
            correctIndex = 1,
            explanation = "After 'T', the first digit of each 4-digit group is the sign (0 = positive, 1 = negative) followed by tenths of °C: 1011 = -1.1°C, 1028 = -2.8°C.",
        ),
        ExamQuestion(
            id = "PAR-10",
            topic = "Standing Lenticular Remarks",
            rawSnippet = "RMK ACSL SW-W",
            prompt = "What flight condition should a pilot anticipate when ACSL is reported in remarks?",
            choices = listOf(
                "Smooth air suitable for high-altitude cruise",
                "Widespread radiation fog forming after sunset",
                "Mountain-wave activity and potential severe turbulence",
                "Warm frontal drizzle with light rime icing",
            ),
            correctIndex = 2,
            explanation = "ACSL (Altocumulus Standing Lenticular) clouds form in the crests of standing mountain waves and warn of strong up/downdrafts and rotor turbulence.",
        ),
        ExamQuestion(
            id = "PAR-11",
            topic = "TAF Change Groups (FM vs BECMG vs TEMPO)",
            rawSnippet = "TEMPO 1614/1618 2SM -TSRA BKN015CB",
            prompt = "How long are temporary conditions in a TEMPO 1614/1618 group expected to last during each occurrence?",
            choices = listOf(
                "Continuously for the entire 4-hour period",
                "Less than 1 hour at a time and less than half of the 4-hour forecast window",
                "At least 2 hours before becoming permanent",
                "Exactly 30% of the 24-hour TAF period",
            ),
            correctIndex = 1,
            explanation = "TEMPO describes temporary fluctuations expected to last less than 1 hour in each instance and in aggregate less than half of the stated time period.",
        ),
        ExamQuestion(
            id = "PAR-12",
            topic = "TAF BECMG Inheritance",
            rawSnippet = "FM161800 24015KT 3SM -RA OVC008 ... BECMG 1622/1624 P6SM NSW",
            prompt = "After 2400Z (once BECMG 1622/1624 P6SM NSW completes), what is the forecast sky condition?",
            choices = listOf(
                "Sky clear (SKC), because NSW clears all clouds",
                "Overcast at 800 ft AGL (OVC008), inherited from the prior FM group",
                "Scattered at 6,000 ft AGL",
                "Unknown until the next routine METAR",
            ),
            correctIndex = 1,
            explanation = "BECMG updates only the elements explicitly listed (visibility → P6SM and weather → NSW). Because no sky condition was included in the BECMG group, OVC008 carries forward.",
        ),
        ExamQuestion(
            id = "PAR-13",
            topic = "PIREP Altitude Reference (MSL vs AGL)",
            rawSnippet = "UA /OV JFK /TM 1420 /FL065 /TP PA28 /SK BKN035-TOP055",
            prompt = "At an airport with a field elevation of 1,000 ft MSL, how high above the ground are the cloud bases in /SK BKN035-TOP055?",
            choices = listOf(
                "3,500 ft AGL",
                "2,500 ft AGL (because PIREP cloud heights are 3,500 ft MSL)",
                "4,500 ft AGL",
                "5,500 ft AGL",
            ),
            correctIndex = 1,
            explanation = "PIREP altitudes (/FL and /SK) are reported in feet MSL from the pilot's altimeter. 3,500 ft MSL minus 1,000 ft field elevation = 2,500 ft AGL.",
        ),
        ExamQuestion(
            id = "PAR-14",
            topic = "AIRMET Types",
            prompt = "Which advisory is issued specifically for IFR conditions and widespread mountain obscuration?",
            choices = listOf(
                "AIRMET Tango",
                "AIRMET Zulu",
                "AIRMET Sierra",
                "Convective SIGMET",
            ),
            correctIndex = 2,
            explanation = "AIRMET Sierra = IFR & Mountain Obscuration; AIRMET Tango = Moderate Turbulence, Surface Winds ≥ 30 kt & LLWS; AIRMET Zulu = Moderate Icing & Freezing Levels.",
        ),
        ExamQuestion(
            id = "PAR-15",
            topic = "AIRMET Tango Criteria",
            prompt = "What sustained surface wind threshold triggers an AIRMET Tango?",
            choices = listOf(
                "15 knots or greater",
                "20 knots or greater",
                "30 knots or greater",
                "50 knots or greater",
            ),
            correctIndex = 2,
            explanation = "AIRMET Tango covers moderate turbulence, sustained surface winds of 30 knots or greater, and non-convective low-level wind shear.",
        ),
        ExamQuestion(
            id = "PAR-16",
            topic = "Convective SIGMET Implications",
            prompt = "Which weather hazards are ALWAYS implied whenever a Convective SIGMET is active?",
            choices = listOf(
                "Light rime icing and MVFR ceilings only",
                "Severe or greater turbulence, severe icing, and low-level wind shear",
                "Widespread radiation fog and steady drizzle",
                "Mountain wave lenticular clouds above FL240",
            ),
            correctIndex = 1,
            explanation = "Any Convective SIGMET automatically implies severe or greater turbulence, severe icing, and low-level wind shear.",
        ),
        ExamQuestion(
            id = "PAR-17",
            topic = "Indefinite Ceiling (VV)",
            rawSnippet = "SPECI KORD 160915Z 00000KT 1/4SM FG VV002 01/01 A2990",
            prompt = "How is VV002 interpreted in this SPECI?",
            choices = listOf(
                "Variable visibility up to 2 SM",
                "Indefinite ceiling (vertical visibility) of 200 ft AGL",
                "Visual approach visibility of 2,000 ft",
                "No ceiling — surface ground fog only",
            ),
            correctIndex = 1,
            explanation = "VV002 indicates an obscured sky with a vertical visibility of 200 ft AGL, which serves as an indefinite ceiling (LIFR).",
        ),
        ExamQuestion(
            id = "PAR-18",
            topic = "True vs Magnetic Wind",
            prompt = "Are wind directions in printed METARs, TAFs, and Winds Aloft referenced to True North or Magnetic North?",
            choices = listOf(
                "Magnetic North in METARs, True North in Winds Aloft",
                "Always True North in written text products",
                "Always Magnetic North to match runway numbers",
                "True North only above 18,000 ft MSL",
            ),
            correctIndex = 1,
            explanation = "Rule of thumb: 'If you read it in text (METAR, TAF, Winds Aloft), it is TRUE north; if you hear it spoken (ATIS/AWOS/Tower), it is MAGNETIC.'",
        ),
        ExamQuestion(
            id = "PAR-19",
            topic = "Estimated Cloud Base AGL",
            prompt = "With a surface temperature of 24°C and a dewpoint of 14°C, what is the approximate cumuliform cloud base AGL?",
            choices = listOf(
                "2,500 ft AGL",
                "4,000 ft AGL",
                "6,000 ft AGL",
                "10,000 ft AGL",
            ),
            correctIndex = 1,
            explanation = "Spread = 24°C − 14°C = 10°C. Using unsaturated lapse convergence (~2.5°C per 1,000 ft): (10 ÷ 2.5) × 1,000 = 4,000 ft AGL.",
        ),
        ExamQuestion(
            id = "PAR-20",
            topic = "Pressure & Density Altitude",
            prompt = "At an airport elevation of 2,000 ft MSL with altimeter 29.42 inHg and hot summer air above ISA, how do Pressure Altitude and Density Altitude compare?",
            choices = listOf(
                "Pressure Altitude is 1,500 ft; Density Altitude is lower than 1,500 ft",
                "Pressure Altitude is 2,500 ft; Density Altitude is significantly higher than 2,500 ft",
                "Both equal 2,000 ft because the altimeter compensates for temperature",
                "Pressure Altitude is 2,500 ft; aircraft takeoff roll is shorter than standard",
            ),
            correctIndex = 1,
            explanation = "PA = 2,000 + (29.92 − 29.42) × 1,000 = 2,500 ft. Above-ISA temperature increases Density Altitude well above 2,500 ft, reducing climb and lengthening takeoff roll.",
        ),
        ExamQuestion(
            id = "PAR-21",
            topic = "Ice Pellets (PL)",
            rawSnippet = "METAR KBOS 161354Z 05014KT 3SM -PL OVC012 M03/M05 A3004",
            prompt = "What condition aloft is strongly indicated when Ice Pellets (PL) are observed at the surface?",
            choices = listOf(
                "Cold, dry air at all altitudes above the surface",
                "A temperature inversion with warmer air and likely freezing rain aloft",
                "Clear skies above 2,000 ft AGL",
                "Severe mountain-wave rotor turbulence",
            ),
            correctIndex = 1,
            explanation = "Ice pellets form when liquid raindrops fall from a warm above-freezing layer aloft into a sub-freezing layer below — climbing into the warm layer risks severe freezing rain.",
        ),
        ExamQuestion(
            id = "PAR-22",
            topic = "Variable Wind Criteria",
            rawSnippet = "24012KT 210V280 vs VRB04KT",
            prompt = "When does a METAR report a variable wind sector like 210V280 instead of VRB?",
            choices = listOf(
                "Whenever wind gusts exceed 15 knots",
                "When wind direction varies by 60° or more and speed exceeds 6 knots",
                "Only during thunderstorms",
                "Whenever wind speed is 6 knots or less",
            ),
            correctIndex = 1,
            explanation = "At ≤ 6 kt, variable wind is encoded VRBffKT. Above 6 kt with directional variation ≥ 60°, the mean direction plus extremes (dddVddd) is reported.",
        ),
        ExamQuestion(
            id = "PAR-23",
            topic = "TAF Low-Level Wind Shear",
            rawSnippet = "WS015/21045KT",
            prompt = "How is WS015/21045KT in a TAF decoded?",
            choices = listOf(
                "Wind shift at 01:15Z to 210° at 45 kt",
                "Low-level wind shear at 1,500 ft AGL; wind at 1,500 ft is 210° true at 45 kt",
                "Surface wind gusts between 15 and 45 kt on Runway 21",
                "Wind shear at 15,000 ft MSL",
            ),
            correctIndex = 1,
            explanation = "WShhh/dddffKT indicates non-convective low-level wind shear up to hhh × 100 ft AGL (1,500 ft AGL), with wind 210° true at 45 kt at that height.",
        ),
        ExamQuestion(
            id = "PAR-24",
            topic = "FDC NOTAMs",
            rawSnippet = "!FDC 6/4321",
            prompt = "What types of information are published as !FDC NOTAMs?",
            choices = listOf(
                "Mowing schedules and taxiway light bulbs only",
                "Regulatory notices such as TFR airspace restrictions and amendments to IAPs/charts",
                "Fuel prices and FBO hours",
                "Routine hourly altimeter settings",
            ),
            correctIndex = 1,
            explanation = "Flight Data Center (!FDC) NOTAMs are regulatory in nature and cover Temporary Flight Restrictions (TFRs) and changes to published instrument procedures and aeronautical charts.",
        ),
        ExamQuestion(
            id = "PAR-25",
            topic = "Rapid Pressure Fall (PRESFR)",
            rawSnippet = "RMK AO2 PRESFR SLP012",
            prompt = "If a pilot flies into an area reporting PRESFR without updating the altimeter setting, how does true altitude compare to indicated altitude?",
            choices = listOf(
                "True altitude is lower than indicated altitude ('High to low, look out below')",
                "True altitude is higher than indicated altitude",
                "True and indicated altitudes remain identical",
                "Only airspeed is affected, not altitude",
            ),
            correctIndex = 0,
            explanation = "Flying into lower pressure without resetting the altimeter makes the aircraft closer to terrain than the altimeter indicates ('High to low, look out below').",
        ),
    )

    fun reviewCard(
        previous: MasteryCardState?,
        tokenId: String,
        grade: ReviewGrade,
        nowEpochMs: Long,
    ): MasteryCardState {
        val base = previous ?: MasteryCardState(tokenId = tokenId)
        val quality = when (grade) {
            ReviewGrade.AGAIN -> 1
            ReviewGrade.HARD -> 3
            ReviewGrade.GOOD -> 4
            ReviewGrade.EASY -> 5
        }

        if (grade == ReviewGrade.AGAIN) {
            val droppedEf = max(1.3, base.easinessFactor - 0.2)
            return base.copy(
                easinessFactor = droppedEf,
                intervalDays = 0,
                repetitions = 0,
                incorrectCount = base.incorrectCount + 1,
                lastReviewedEpochMs = nowEpochMs,
                nextDueEpochMs = nowEpochMs + LAPSE_RETRY_MS,
            )
        }

        val efDelta = 0.1 - (5 - quality) * (0.08 + (5 - quality) * 0.02)
        val nextEf = max(1.3, base.easinessFactor + efDelta)
        val nextReps = base.repetitions + 1
        val nextIntervalDays = when (nextReps) {
            1 -> if (grade == ReviewGrade.EASY) 3 else 1
            2 -> if (grade == ReviewGrade.EASY) 7 else if (grade == ReviewGrade.HARD) 2 else 4
            else -> {
                val mult = if (grade == ReviewGrade.EASY) nextEf * 1.25 else if (grade == ReviewGrade.HARD) 1.2 else nextEf
                max(base.intervalDays + 1, (base.intervalDays * mult).roundToInt())
            }
        }

        return base.copy(
            easinessFactor = (nextEf * 100.0).roundToInt() / 100.0,
            intervalDays = nextIntervalDays,
            repetitions = nextReps,
            correctCount = base.correctCount + 1,
            lastReviewedEpochMs = nowEpochMs,
            nextDueEpochMs = nowEpochMs + nextIntervalDays * DAY_MS,
        )
    }

    fun selectDueFlashcards(
        progress: Map<String, MasteryCardState>,
        nowEpochMs: Long,
        limit: Int = 15,
    ): List<FlashcardPrompt> {
        return flashcards.sortedWith(
            compareBy<FlashcardPrompt> { card ->
                val state = progress[card.tokenId]
                when {
                    state == null -> 1 // Unseen second
                    state.nextDueEpochMs <= nowEpochMs && state.incorrectCount > state.correctCount -> 0 // Weakest due first
                    state.nextDueEpochMs <= nowEpochMs -> 0
                    else -> 2
                }
            }.thenBy { card ->
                progress[card.tokenId]?.nextDueEpochMs ?: 0L
            }
        ).take(limit)
    }
}
