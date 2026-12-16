package com.geodar.zuluwx.core.parser

import com.geodar.zuluwx.core.parser.model.DecodedToken
import com.geodar.zuluwx.core.parser.model.FlightCategory
import com.geodar.zuluwx.core.parser.model.FlightCategoryAssessment
import com.geodar.zuluwx.core.parser.model.MetarSlot
import com.geodar.zuluwx.core.parser.model.MetarSlotStatus
import com.geodar.zuluwx.core.parser.model.ParsedMetar
import com.geodar.zuluwx.core.parser.model.RvrInfo
import com.geodar.zuluwx.core.parser.model.SkyCoverage
import com.geodar.zuluwx.core.parser.model.SkyLayer
import com.geodar.zuluwx.core.parser.model.VariableWindRange
import com.geodar.zuluwx.core.parser.model.VisibilityInfo
import com.geodar.zuluwx.core.parser.model.WeatherPhenomenon
import com.geodar.zuluwx.core.parser.model.WeatherProductType
import com.geodar.zuluwx.core.parser.model.WindInfo
import java.util.Locale
import kotlin.math.roundToInt

object MetarParser {

    private val STATION_REGEX = Regex("""^[A-Z][A-Z0-9]{3}$""")
    private val TIME_REGEX = Regex("""^(\d{2})(\d{2})(\d{2})Z$""")
    private val MODIFIERS = setOf("AUTO", "COR", "CCA", "CCB", "RTD")
    private val WIND_REGEX = Regex("""^(VRB|\d{3})(\d{2,3})(?:G(\d{2,3}))?(KT|MPS|KMH)$""")
    private val VAR_WIND_REGEX = Regex("""^(\d{3})V(\d{3})$""")
    private val VIS_WHOLE_OR_FRAC_SM_REGEX = Regex("""^([MP])?(?:(\d+)(?:/(\d+))?)SM$""")
    private val WHOLE_INT_REGEX = Regex("""^\d+$""")
    private val FRAC_SM_REGEX = Regex("""^(\d+)/(\d+)SM$""")
    private val METERS_VIS_REGEX = Regex("""^(\d{4})(?:NDV|[NESW]{1,2})?$""")
    private val RVR_REGEX = Regex("""^R(\d{2}[LCR]?)/([MP])?(\d{4})(?:V([MP])?(\d{4}))?(?:FT)?([UDN])?$""")
    private val SKY_CLEAR_CODES = setOf("CLR", "SKC", "NSC", "NCD")
    private val SKY_LAYER_REGEX = Regex("""^(FEW|SCT|BKN|OVC)(\d{3})(CB|TCU)?$""")
    private val VV_REGEX = Regex("""^VV(\d{3}|///)$""")
    private val TEMP_DEW_REGEX = Regex("""^(M?\d{2})/(M?\d{2}|/{2,3})?$""")
    private val ALTIMETER_A_REGEX = Regex("""^A(\d{4})$""")
    private val ALTIMETER_Q_REGEX = Regex("""^Q(\d{4})$""")

    fun parse(rawInput: String): ParsedMetar {
        val cleaned = rawInput.trim().trimEnd('=').replace(Regex("""\s+"""), " ")
        if (cleaned.isBlank()) {
            return emptyParsedMetar(rawInput)
        }

        val words = cleaned.split(" ")
        val rmkIndex = words.indexOf("RMK")
        val bodyWords = if (rmkIndex >= 0) words.subList(0, rmkIndex) else words
        val remarkWords = if (rmkIndex >= 0 && rmkIndex + 1 < words.size) {
            words.subList(rmkIndex + 1, words.size)
        } else {
            emptyList()
        }

        var productType = WeatherProductType.METAR
        var station: String? = null
        var dayOfMonth: Int? = null
        var hourUtc: Int? = null
        var minuteUtc: Int? = null
        val modifiers = mutableListOf<String>()
        var wind: WindInfo? = null
        var variableWind: VariableWindRange? = null
        var visibility: VisibilityInfo? = null
        val rvrs = mutableListOf<RvrInfo>()
        val weatherList = mutableListOf<WeatherPhenomenon>()
        val skyLayers = mutableListOf<SkyLayer>()
        var temperatureC: Int? = null
        var dewpointC: Int? = null
        var altimeterInHg: Double? = null
        var altimeterHpa: Int? = null
        val unrecognized = mutableListOf<String>()

        val bodyTokens = mutableListOf<DecodedToken>()
        val slotValues = MetarSlot.entries.associateWith { mutableListOf<String>() }

        var idx = 0
        if (bodyWords.firstOrNull() == "METAR" || bodyWords.firstOrNull() == "SPECI") {
            val typeWord = bodyWords[0]
            productType = if (typeWord == "SPECI") WeatherProductType.SPECI else WeatherProductType.METAR
            slotValues.getValue(MetarSlot.REPORT_TYPE) += typeWord
            bodyTokens += DecodedToken(
                id = "TYPE:$typeWord",
                rawText = typeWord,
                label = "Report Type",
                plainMeaning = if (typeWord == "SPECI") {
                    "Special unscheduled aviation weather report issued for a significant threshold change (e.g., flight category shift, wind shift, thunderstorm, or freezing precip)."
                } else {
                    "Routine hourly aviation surface weather observation."
                },
                slot = MetarSlot.REPORT_TYPE,
                isAlert = typeWord == "SPECI",
            )
            idx++
        }

        if (idx < bodyWords.size && STATION_REGEX.matches(bodyWords[idx]) && !TIME_REGEX.matches(bodyWords[idx])) {
            val stn = bodyWords[idx]
            station = stn
            slotValues.getValue(MetarSlot.STATION_ICAO) += stn
            bodyTokens += DecodedToken(
                id = "STATION:ICAO",
                rawText = stn,
                label = "Station ICAO",
                plainMeaning = "4-character ICAO airport/weather station identifier ($stn).",
                slot = MetarSlot.STATION_ICAO,
                pilotNote = if (stn.startsWith("K")) "Continental US stations begin with 'K' followed by the 3-letter FAA identifier." else null,
            )
            idx++
        }

        while (idx < bodyWords.size) {
            val w = bodyWords[idx]

            // Timestamp ddhhmmZ
            val timeMatch = TIME_REGEX.matchEntire(w)
            if (timeMatch != null && dayOfMonth == null) {
                val d = timeMatch.groupValues[1].toInt()
                val h = timeMatch.groupValues[2].toInt()
                val m = timeMatch.groupValues[3].toInt()
                dayOfMonth = d
                hourUtc = h
                minuteUtc = m
                slotValues.getValue(MetarSlot.DAY_TIME_ZULU) += w
                bodyTokens += DecodedToken(
                    id = "TIME:ZULU",
                    rawText = w,
                    label = "Observation Time (UTC)",
                    plainMeaning = "Observed on day $d of the month at ${String.format(Locale.US, "%02d:%02d", h, m)} UTC (Zulu).",
                    slot = MetarSlot.DAY_TIME_ZULU,
                    mnemonic = "ddhhmmZ = Day of month (dd), Hour (hh), Minute (mm) in UTC ('Zulu' = UTC+0).",
                )
                idx++
                continue
            }

            // Modifiers AUTO / COR
            if (w in MODIFIERS) {
                modifiers += w
                slotValues.getValue(MetarSlot.MODIFIER) += w
                val meaning = when (w) {
                    "AUTO" -> "Fully automated report sent with zero human observer intervention."
                    "COR" -> "Corrected report replacing an earlier erroneous transmission."
                    "RTD" -> "Routine delayed observation."
                    else -> "Report transmission modifier ($w)."
                }
                bodyTokens += DecodedToken(
                    id = "MOD:$w",
                    rawText = w,
                    label = "Report Modifier",
                    plainMeaning = meaning,
                    slot = MetarSlot.MODIFIER,
                )
                idx++
                continue
            }

            // Surface Wind
            val windMatch = WIND_REGEX.matchEntire(w)
            if (windMatch != null && wind == null) {
                val (parsedWind, token) = decodeWind(w, windMatch)
                wind = parsedWind
                slotValues.getValue(MetarSlot.WIND) += w
                bodyTokens += token
                idx++
                continue
            }

            // Variable Wind Range dddVddd
            val varWindMatch = VAR_WIND_REGEX.matchEntire(w)
            if (varWindMatch != null && variableWind == null) {
                val from = varWindMatch.groupValues[1].toInt()
                val to = varWindMatch.groupValues[2].toInt()
                variableWind = VariableWindRange(w, from, to)
                slotValues.getValue(MetarSlot.VARIABLE_WIND) += w
                bodyTokens += DecodedToken(
                    id = "WIND:VARIABLE_RANGE",
                    rawText = w,
                    label = "Variable Wind Sector",
                    plainMeaning = "Wind direction is swinging clockwise between ${String.format(Locale.US, "%03d", from)}° and ${String.format(Locale.US, "%03d", to)}° true.",
                    slot = MetarSlot.VARIABLE_WIND,
                    pilotNote = "Reported when wind direction varies ≥ 60° and speed is > 6 kt (at ≤ 6 kt, VRBffKT is used instead).",
                )
                idx++
                continue
            }

            // Mixed-number Statute Mile Visibility (e.g., "1 3/4SM")
            if (WHOLE_INT_REGEX.matches(w) && idx + 1 < bodyWords.size && FRAC_SM_REGEX.matches(bodyWords[idx + 1]) && visibility == null) {
                val fracMatch = FRAC_SM_REGEX.matchEntire(bodyWords[idx + 1])!!
                val whole = w.toInt()
                val num = fracMatch.groupValues[1].toDouble()
                val den = fracMatch.groupValues[2].toDouble().coerceAtLeast(1.0)
                val sm = whole + (num / den)
                val combinedRaw = "$w ${bodyWords[idx + 1]}"
                visibility = VisibilityInfo(raw = combinedRaw, statuteMiles = sm)
                slotValues.getValue(MetarSlot.VISIBILITY) += combinedRaw
                bodyTokens += buildVisibilityToken(combinedRaw, sm, isLessThan = false, isGreaterThan = false)
                idx += 2
                continue
            }

            // Single-token SM Visibility (e.g. "10SM", "M1/4SM", "P6SM", "1/2SM")
            val visSmMatch = VIS_WHOLE_OR_FRAC_SM_REGEX.matchEntire(w)
            if (visSmMatch != null && visibility == null) {
                val prefix = visSmMatch.groupValues[1]
                val num = visSmMatch.groupValues[2].toDouble()
                val denStr = visSmMatch.groupValues[3]
                val sm = if (denStr.isNotEmpty()) num / denStr.toDouble().coerceAtLeast(1.0) else num
                val isLess = prefix == "M"
                val isGreater = prefix == "P"
                visibility = VisibilityInfo(
                    raw = w,
                    statuteMiles = sm,
                    isLessThan = isLess,
                    isGreaterThan = isGreater,
                )
                slotValues.getValue(MetarSlot.VISIBILITY) += w
                bodyTokens += buildVisibilityToken(w, sm, isLess, isGreater)
                idx++
                continue
            }

            // CAVOK (International Ceiling And Visibility OK)
            if (w == "CAVOK" && visibility == null) {
                visibility = VisibilityInfo(raw = w, statuteMiles = 10.0, isGreaterThan = true, meters = 10000, isCavok = true)
                skyLayers += SkyLayer(raw = w, coverage = SkyCoverage.CAVOK, altitudeFeetAgl = null)
                slotValues.getValue(MetarSlot.VISIBILITY) += w
                slotValues.getValue(MetarSlot.SKY_CONDITION) += w
                bodyTokens += DecodedToken(
                    id = "VIS:CAVOK",
                    rawText = w,
                    label = "Ceiling & Visibility OK",
                    plainMeaning = "Visibility ≥ 10 km (6.2 SM), no cloud below 5,000 ft AGL (or MSA), no CB/TCU, and no significant weather.",
                    slot = MetarSlot.VISIBILITY,
                    mnemonic = "CAVOK = Ceiling And Visibility OK (replaces Visibility, Weather, and Sky groups in ICAO reports).",
                )
                idx++
                continue
            }

            // International 4-digit Meters Visibility (e.g., "9999", "0800")
            val metersMatch = METERS_VIS_REGEX.matchEntire(w)
            if (metersMatch != null && visibility == null && altimeterInHg == null && altimeterHpa == null) {
                val meters = metersMatch.groupValues[1].toInt()
                val sm = if (meters == 9999) 7.0 else (meters / 1609.344)
                visibility = VisibilityInfo(
                    raw = w,
                    statuteMiles = sm,
                    isGreaterThan = meters == 9999,
                    meters = meters,
                )
                slotValues.getValue(MetarSlot.VISIBILITY) += w
                val meaning = if (meters == 9999) {
                    "Prevailing visibility 10 km (6.2 SM) or greater."
                } else {
                    "Prevailing visibility $meters meters (${String.format(Locale.US, "%.2f", sm)} SM)."
                }
                bodyTokens += DecodedToken(
                    id = "VIS:METERS",
                    rawText = w,
                    label = "Prevailing Visibility (ICAO)",
                    plainMeaning = meaning,
                    slot = MetarSlot.VISIBILITY,
                )
                idx++
                continue
            }

            // Runway Visual Range (RVR)
            val rvrMatch = RVR_REGEX.matchEntire(w)
            if (rvrMatch != null) {
                val (rvr, token) = decodeRvr(w, rvrMatch)
                rvrs += rvr
                slotValues.getValue(MetarSlot.RVR) += w
                bodyTokens += token
                idx++
                continue
            }

            // Sky Clear codes
            if (w in SKY_CLEAR_CODES) {
                val cov = SkyCoverage.valueOf(w)
                skyLayers += SkyLayer(raw = w, coverage = cov, altitudeFeetAgl = null)
                slotValues.getValue(MetarSlot.SKY_CONDITION) += w
                val meaning = when (w) {
                    "CLR" -> "Clear below 12,000 ft AGL (reported by automated ASOS/AWOS laser ceilometer)."
                    "SKC" -> "Sky completely clear at all altitudes (reported by human observer)."
                    "NSC" -> "No Significant Cloud below 5,000 ft AGL and no CB/TCU."
                    else -> "No Cloud Detected by automated sensor."
                }
                bodyTokens += DecodedToken(
                    id = "SKY:$w",
                    rawText = w,
                    label = "Sky Condition",
                    plainMeaning = meaning,
                    slot = MetarSlot.SKY_CONDITION,
                    pilotNote = if (w == "CLR") "FAA exam distinction: CLR = automated sensor clear up to 12,000 ft AGL (high cirrus could still exist above 12,000 ft); SKC = observer sky clear." else null,
                )
                idx++
                continue
            }

            // Sky Layers (FEW/SCT/BKN/OVC + hhh + optional CB/TCU)
            val skyMatch = SKY_LAYER_REGEX.matchEntire(w)
            if (skyMatch != null) {
                val (layer, token) = decodeSkyLayer(w, skyMatch)
                skyLayers += layer
                slotValues.getValue(MetarSlot.SKY_CONDITION) += w
                bodyTokens += token
                idx++
                continue
            }

            // Vertical Visibility (Indefinite Ceiling VVhhh)
            val vvMatch = VV_REGEX.matchEntire(w)
            if (vvMatch != null) {
                val hStr = vvMatch.groupValues[1]
                val ft = hStr.toIntOrNull()?.times(100)
                skyLayers += SkyLayer(raw = w, coverage = SkyCoverage.VV, altitudeFeetAgl = ft)
                slotValues.getValue(MetarSlot.SKY_CONDITION) += w
                bodyTokens += DecodedToken(
                    id = "SKY:VV",
                    rawText = w,
                    label = "Vertical Visibility (Indefinite Ceiling)",
                    plainMeaning = if (ft != null) {
                        "Sky obscured (fog, blowing snow, or smoke); vertical visibility into obscuration is $ft ft AGL — counts as an indefinite ceiling."
                    } else {
                        "Sky obscured; vertical visibility unavailable."
                    },
                    slot = MetarSlot.SKY_CONDITION,
                    mathSteps = if (ft != null) listOf("$hStr × 100 ft = $ft ft AGL indefinite ceiling") else emptyList(),
                    pilotNote = "FAA exam rule: VV (Vertical Visibility) always counts as a ceiling for IFR/LIFR minimums.",
                    isAlert = (ft ?: 0) < 1000,
                )
                idx++
                continue
            }

            // Temperature / Dewpoint (e.g. "18/11", "M01/M03", "15///")
            val tdMatch = TEMP_DEW_REGEX.matchEntire(w)
            if (tdMatch != null && temperatureC == null) {
                val t = parseSignedMetarInt(tdMatch.groupValues[1])
                val dRaw = tdMatch.groupValues[2]
                val d = if (dRaw.isNotEmpty() && !dRaw.startsWith("/")) parseSignedMetarInt(dRaw) else null
                temperatureC = t
                dewpointC = d
                slotValues.getValue(MetarSlot.TEMP_DEWPOINT) += w
                val spreadNote = if (d != null && (t - d) <= 3) {
                    "Temp/dewpoint spread is only ${t - d}°C — watch closely for fog or low stratus formation."
                } else {
                    "METAR temperatures use whole °C, with 'M' ('Minus') indicating sub-zero values."
                }
                bodyTokens += DecodedToken(
                    id = "TEMP:TD",
                    rawText = w,
                    label = "Temperature / Dewpoint",
                    plainMeaning = if (d != null) {
                        "Ambient temperature $t°C, dewpoint $d°C (spread ${t - d}°C)."
                    } else {
                        "Ambient temperature $t°C (dewpoint unavailable)."
                    },
                    slot = MetarSlot.TEMP_DEWPOINT,
                    mnemonic = "M = Minus (below 0°C). Cloud base AGL ≈ ((Temp − Dewpoint) ÷ 2.5) × 1,000 ft.",
                    pilotNote = spreadNote,
                )
                idx++
                continue
            }

            // US Altimeter Axxxx (hundredths of inHg)
            val altAMatch = ALTIMETER_A_REGEX.matchEntire(w)
            if (altAMatch != null) {
                val digits = altAMatch.groupValues[1]
                val inHg = digits.toInt() / 100.0
                val fmt = String.format(Locale.US, "%.2f", inHg)
                altimeterInHg = inHg
                slotValues.getValue(MetarSlot.ALTIMETER) += w
                bodyTokens += DecodedToken(
                    id = "ALT:INHG",
                    rawText = w,
                    label = "Altimeter Setting",
                    plainMeaning = "Altimeter setting $fmt inches of mercury (inHg) — standard sea-level pressure is 29.92 inHg.",
                    slot = MetarSlot.ALTIMETER,
                    mathSteps = listOf("A$digits → $digits ÷ 100 = $fmt inHg"),
                )
                idx++
                continue
            }

            // International Altimeter Qxxxx (hPa)
            val altQMatch = ALTIMETER_Q_REGEX.matchEntire(w)
            if (altQMatch != null) {
                val hpa = altQMatch.groupValues[1].toInt()
                val inHg = hpa * 0.029529983
                val fmtInHg = String.format(Locale.US, "%.2f", inHg)
                altimeterHpa = hpa
                altimeterInHg = inHg
                slotValues.getValue(MetarSlot.ALTIMETER) += w
                bodyTokens += DecodedToken(
                    id = "ALT:QNH",
                    rawText = w,
                    label = "Altimeter (QNH)",
                    plainMeaning = "QNH altimeter setting $hpa hPa (equivalent to $fmtInHg inHg; standard is 1013.25 hPa).",
                    slot = MetarSlot.ALTIMETER,
                    mathSteps = listOf("$hpa hPa × 0.02953 = $fmtInHg inHg"),
                )
                idx++
                continue
            }

            // Present Weather phenomena (-RA, BR, +FZRA, VCSH, etc.)
            val wxResult = WeatherLexicon.parseWeatherToken(w, MetarSlot.WEATHER)
            if (wxResult != null) {
                weatherList += wxResult.first
                slotValues.getValue(MetarSlot.WEATHER) += w
                bodyTokens += wxResult.second
                idx++
                continue
            }

            // Unrecognized token — never throw!
            unrecognized += w
            bodyTokens += DecodedToken(
                id = "UNKNOWN:TOKEN",
                rawText = w,
                label = "Unrecognized Group",
                plainMeaning = "Non-standard or corrupted weather group ($w).",
            )
            idx++
        }

        val remarksResult = if (rmkIndex >= 0) {
            val rmkLeadToken = DecodedToken(
                id = "RMK:MARKER",
                rawText = "RMK",
                label = "Remarks Divider",
                plainMeaning = "Marks the end of the standard ICAO body and the start of national supplemental remarks.",
                slot = MetarSlot.REMARKS,
            )
            val parsedRmk = MetarRemarksParser.parse(remarkWords)
            slotValues.getValue(MetarSlot.REMARKS) += (listOf("RMK") + parsedRmk.tokens.map { it.rawText })
            parsedRmk.copy(tokens = listOf(rmkLeadToken) + parsedRmk.tokens)
        } else {
            RemarksParseResult(
                tokens = emptyList(),
                stationAutomationType = null,
                seaLevelPressureHpa = null,
                exactTemperatureC = null,
                exactDewpointC = null,
                maintenanceNeeded = false,
            )
        }

        val flightCat = assessFlightCategory(visibility?.statuteMiles, skyLayers)
        val slotStrip = buildSlotStrip(slotValues, visibility)

        return ParsedMetar(
            rawText = cleaned,
            productType = productType,
            station = station,
            dayOfMonth = dayOfMonth,
            hourUtc = hourUtc,
            minuteUtc = minuteUtc,
            modifiers = modifiers,
            wind = wind,
            variableWind = variableWind,
            visibility = visibility,
            rvrs = rvrs,
            weather = weatherList,
            skyLayers = skyLayers,
            temperatureC = temperatureC,
            dewpointC = dewpointC,
            exactTemperatureC = remarksResult.exactTemperatureC,
            exactDewpointC = remarksResult.exactDewpointC,
            altimeterInHg = altimeterInHg,
            altimeterHpa = altimeterHpa,
            seaLevelPressureHpa = remarksResult.seaLevelPressureHpa,
            stationAutomationType = remarksResult.stationAutomationType,
            maintenanceNeeded = remarksResult.maintenanceNeeded,
            flightCategory = flightCat,
            tokens = bodyTokens + remarksResult.tokens,
            remarkTokens = remarksResult.tokens.filter { it.id != "RMK:MARKER" },
            slotStrip = slotStrip,
            unrecognizedTokens = unrecognized,
        )
    }

    fun assessFlightCategory(
        visibilitySm: Double?,
        skyLayers: List<SkyLayer>,
    ): FlightCategoryAssessment {
        val ceilingLayer = skyLayers
            .filter { it.coverage.isCeiling && it.altitudeFeetAgl != null }
            .minByOrNull { it.altitudeFeetAgl!! }
        val ceilingFt = ceilingLayer?.altitudeFeetAgl

        val lowNonCeilingLayers = skyLayers.filter {
            (it.coverage == SkyCoverage.FEW || it.coverage == SkyCoverage.SCT) &&
                (it.altitudeFeetAgl ?: Int.MAX_VALUE) <= 3000
        }

        val ceilingCat = ceilingFt?.let { ft ->
            when {
                ft < 500 -> FlightCategory.LIFR
                ft < 1000 -> FlightCategory.IFR
                ft <= 3000 -> FlightCategory.MVFR
                else -> FlightCategory.VFR
            }
        }

        val visCat = visibilitySm?.let { sm ->
            when {
                sm < 1.0 -> FlightCategory.LIFR
                sm < 3.0 -> FlightCategory.IFR
                sm <= 5.0 -> FlightCategory.MVFR
                else -> FlightCategory.VFR
            }
        }

        if (ceilingCat == null && visCat == null && skyLayers.isEmpty()) {
            return FlightCategoryAssessment(
                category = FlightCategory.UNKNOWN,
                ceilingFeetAgl = null,
                visibilityStatuteMiles = null,
                ceilingCategory = null,
                visibilityCategory = null,
                triggerSummary = "Insufficient ceiling or visibility data to classify flight category.",
            )
        }

        val effectiveCeilingCat = ceilingCat ?: FlightCategory.VFR
        val effectiveVisCat = visCat ?: FlightCategory.VFR
        val overall = worstCategory(effectiveCeilingCat, effectiveVisCat)

        val triggerSummary = buildTriggerSummary(overall, ceilingFt, ceilingLayer, visibilitySm, ceilingCat, visCat)
        val examNote = when {
            lowNonCeilingLayers.isNotEmpty() && (ceilingFt == null || lowNonCeilingLayers.first().altitudeFeetAgl!! < ceilingFt) -> {
                val codes = lowNonCeilingLayers.joinToString(", ") { "${it.coverage.name} (${it.altitudeFeetAgl} ft)" }
                "FAA ceiling rule: $codes ${if (lowNonCeilingLayers.size == 1) "is" else "are"} not a ceiling. Only BKN (5/8–7/8), OVC (8/8), or VV count as ceilings."
            }
            ceilingLayer?.coverage == SkyCoverage.VV -> {
                "Vertical Visibility (${ceilingLayer.raw}) establishes an indefinite ceiling at $ceilingFt ft AGL."
            }
            else -> null
        }

        return FlightCategoryAssessment(
            category = overall,
            ceilingFeetAgl = ceilingFt,
            visibilityStatuteMiles = visibilitySm,
            ceilingCategory = ceilingCat,
            visibilityCategory = visCat,
            triggerSummary = triggerSummary,
            examNote = examNote,
        )
    }

    private fun worstCategory(a: FlightCategory, b: FlightCategory): FlightCategory {
        fun rank(c: FlightCategory): Int = when (c) {
            FlightCategory.LIFR -> 4
            FlightCategory.IFR -> 3
            FlightCategory.MVFR -> 2
            FlightCategory.VFR -> 1
            FlightCategory.UNKNOWN -> 0
        }
        return if (rank(a) >= rank(b)) a else b
    }

    private fun buildTriggerSummary(
        overall: FlightCategory,
        ceilingFt: Int?,
        ceilingLayer: SkyLayer?,
        visSm: Double?,
        ceilingCat: FlightCategory?,
        visCat: FlightCategory?,
    ): String {
        if (overall == FlightCategory.VFR) {
            val ceilDesc = ceilingFt?.let { "ceiling ${String.format(Locale.US, "%,d", it)} ft AGL (> 3,000 ft)" } ?: "no ceiling"
            val visDesc = visSm?.let { "visibility ${formatSm(it)} SM (> 5 SM)" } ?: "unrestricted visibility"
            return "VFR — $ceilDesc and $visDesc."
        }
        val reasons = mutableListOf<String>()
        if (ceilingCat == overall && ceilingFt != null) {
            val kind = when (ceilingLayer?.coverage) {
                SkyCoverage.VV -> "indefinite ceiling (VV)"
                SkyCoverage.OVC -> "overcast ceiling"
                else -> "broken ceiling"
            }
            reasons += "$kind at ${String.format(Locale.US, "%,d", ceilingFt)} ft AGL"
        }
        if (visCat == overall && visSm != null) {
            reasons += "visibility ${formatSm(visSm)} SM"
        }
        return "${overall.name} triggered by ${reasons.joinToString(" and ")}."
    }

    private fun decodeWind(raw: String, match: MatchResult): Pair<WindInfo, DecodedToken> {
        val dirPart = match.groupValues[1]
        val spdRaw = match.groupValues[2].toInt()
        val gustRaw = match.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()
        val unit = match.groupValues[4]

        fun toKnots(v: Int): Int = when (unit) {
            "MPS" -> (v * 1.943844).roundToInt()
            "KMH" -> (v * 0.539957).roundToInt()
            else -> v
        }

        val spdKt = toKnots(spdRaw)
        val gustKt = gustRaw?.let(::toKnots)
        val isCalm = dirPart == "000" && spdRaw == 0
        val isVariable = dirPart == "VRB"
        val dirDeg = if (isCalm || isVariable) null else dirPart.toInt()

        val windInfo = WindInfo(
            raw = raw,
            isCalm = isCalm,
            isVariable = isVariable,
            directionTrueDeg = dirDeg,
            speedKt = spdKt,
            gustKt = gustKt,
            originalUnit = unit,
            originalSpeed = spdRaw,
            originalGust = gustRaw,
        )

        val unitNote = if (unit != "KT") " (converted from $spdRaw $unit)" else ""
        val meaning = when {
            isCalm -> "Winds calm (< 3 knots)."
            isVariable -> "Wind direction variable at $spdKt knots${gustKt?.let { ", gusting to $it knots" }.orEmpty()}$unitNote."
            else -> "Wind from ${String.format(Locale.US, "%03d", dirDeg)}° TRUE at $spdKt knots${gustKt?.let { ", gusting to $it knots" }.orEmpty()}$unitNote."
        }
        val mathSteps = if (unit == "MPS") {
            listOf("$spdRaw m/s × 1.944 = $spdKt knots")
        } else {
            emptyList()
        }

        val token = DecodedToken(
            id = if (gustKt != null) "WIND:GUST" else if (isCalm) "WIND:CALM" else "WIND:SURFACE",
            rawText = raw,
            label = "Surface Wind",
            plainMeaning = meaning,
            slot = MetarSlot.WIND,
            mnemonic = "Written wind (METAR/TAF/Winds Aloft) is always TRUE north; spoken wind (ATIS/Tower) is MAGNETIC ('If you read it, it's true').",
            mathSteps = mathSteps,
            isAlert = (gustKt ?: spdKt) >= 25,
        )
        return windInfo to token
    }

    private fun buildVisibilityToken(
        raw: String,
        sm: Double,
        isLessThan: Boolean,
        isGreaterThan: Boolean,
    ): DecodedToken {
        val qualifier = when {
            isLessThan -> "less than "
            isGreaterThan -> "greater than "
            else -> ""
        }
        return DecodedToken(
            id = if (isLessThan) "VIS:LESS_THAN_SM" else "VIS:SM",
            rawText = raw,
            label = "Prevailing Visibility",
            plainMeaning = "Prevailing horizontal visibility is $qualifier${formatSm(sm)} statute miles (SM).",
            slot = MetarSlot.VISIBILITY,
            pilotNote = "Prevailing visibility is the greatest visibility equaled or exceeded around at least half (180°) of the horizon circle.",
            isAlert = sm < 3.0,
        )
    }

    private fun decodeRvr(raw: String, match: MatchResult): Pair<RvrInfo, DecodedToken> {
        val rwy = match.groupValues[1]
        val minPref = match.groupValues[2].takeIf { it.isNotEmpty() }
        val minFt = match.groupValues[3].toInt()
        val maxPref = match.groupValues[4].takeIf { it.isNotEmpty() }
        val maxFt = match.groupValues[5].takeIf { it.isNotEmpty() }?.toInt()
        val trend = match.groupValues[6].takeIf { it.isNotEmpty() }

        val rvr = RvrInfo(
            raw = raw,
            runwayIdent = rwy,
            minFeet = minFt,
            maxFeet = maxFt,
            minPrefix = minPref,
            maxPrefix = maxPref,
            trend = trend,
        )

        fun fmtVal(pref: String?, ft: Int): String = when (pref) {
            "M" -> "less than ${String.format(Locale.US, "%,d", ft)} ft"
            "P" -> "more than ${String.format(Locale.US, "%,d", ft)} ft"
            else -> "${String.format(Locale.US, "%,d", ft)} ft"
        }

        val trendText = when (trend) {
            "U" -> " (trending upward)"
            "D" -> " (trending downward)"
            "N" -> " (no distinct change)"
            else -> ""
        }

        val meaning = if (maxFt != null) {
            "Runway $rwy visual range varies between ${fmtVal(minPref, minFt)} and ${fmtVal(maxPref, maxFt)}$trendText."
        } else {
            "Runway $rwy visual range is ${fmtVal(minPref, minFt)}$trendText."
        }

        val token = DecodedToken(
            id = "RVR:RUNWAY",
            rawText = raw,
            label = "Runway Visual Range",
            plainMeaning = meaning,
            slot = MetarSlot.RVR,
            mnemonic = "M = Minus (less than sensor minimum), P = Plus (greater than sensor maximum).",
        )
        return rvr to token
    }

    private fun decodeSkyLayer(raw: String, match: MatchResult): Pair<SkyLayer, DecodedToken> {
        val cov = SkyCoverage.valueOf(match.groupValues[1])
        val hundreds = match.groupValues[2]
        val ft = hundreds.toInt() * 100
        val conv = match.groupValues[3].takeIf { it.isNotEmpty() }

        val layer = SkyLayer(raw = raw, coverage = cov, altitudeFeetAgl = ft, convectiveType = conv)
        val oktas = when (cov) {
            SkyCoverage.FEW -> "Few clouds (1/8 to 2/8 sky coverage) — NOT a ceiling"
            SkyCoverage.SCT -> "Scattered clouds (3/8 to 4/8 sky coverage) — NOT a ceiling"
            SkyCoverage.BKN -> "Broken clouds (5/8 to 7/8 sky coverage) — COUNTS as a ceiling"
            SkyCoverage.OVC -> "Overcast clouds (8/8 full sky coverage) — COUNTS as a ceiling"
            else -> cov.name
        }
        val convDesc = when (conv) {
            "CB" -> " with embedded Cumulonimbus (thunderstorm cloud)"
            "TCU" -> " with Towering Cumulus (strong convective build-up)"
            else -> ""
        }
        val token = DecodedToken(
            id = "SKY:${cov.name}",
            rawText = raw,
            label = "Sky Layer (AGL)",
            plainMeaning = "$oktas at ${String.format(Locale.US, "%,d", ft)} ft AGL$convDesc.",
            slot = MetarSlot.SKY_CONDITION,
            mathSteps = listOf("$hundreds × 100 ft = ${String.format(Locale.US, "%,d", ft)} ft AGL (Above Ground Level)"),
            pilotNote = "METAR cloud bases are always reported in feet AGL (Above Ground Level), unlike PIREPs which use feet MSL.",
            isAlert = conv != null || (cov.isCeiling && ft < 1000),
        )
        return layer to token
    }

    private fun buildSlotStrip(
        slotValues: Map<MetarSlot, List<String>>,
        visibility: VisibilityInfo?,
    ): List<MetarSlotStatus> = MetarSlot.entries.map { slot ->
        val values = slotValues[slot].orEmpty()
        val present = values.isNotEmpty()
        val explanation = if (present) {
            "Present in report: ${values.joinToString(" ")}"
        } else if (visibility?.isCavok == true && (slot == MetarSlot.WEATHER || slot == MetarSlot.RVR)) {
            "Omitted because CAVOK guarantees ≥ 10 km visibility, no clouds below 5,000 ft, and no significant weather."
        } else {
            slot.defaultOmittedReason
        }
        MetarSlotStatus(
            slot = slot,
            isPresent = present,
            rawValues = values,
            explanation = explanation,
        )
    }

    private fun parseSignedMetarInt(raw: String): Int =
        if (raw.startsWith("M")) -raw.drop(1).toInt() else raw.toInt()

    private fun formatSm(sm: Double): String {
        val roundedInt = sm.roundToInt()
        return if (kotlin.math.abs(sm - roundedInt) < 0.001) {
            roundedInt.toString()
        } else {
            String.format(Locale.US, "%.2f", sm).trimEnd('0').trimEnd('.')
        }
    }

    private fun emptyParsedMetar(rawInput: String): ParsedMetar = ParsedMetar(
        rawText = rawInput.trim(),
        productType = WeatherProductType.UNKNOWN,
        station = null,
        dayOfMonth = null,
        hourUtc = null,
        minuteUtc = null,
        modifiers = emptyList(),
        wind = null,
        variableWind = null,
        visibility = null,
        rvrs = emptyList(),
        weather = emptyList(),
        skyLayers = emptyList(),
        temperatureC = null,
        dewpointC = null,
        exactTemperatureC = null,
        exactDewpointC = null,
        altimeterInHg = null,
        altimeterHpa = null,
        seaLevelPressureHpa = null,
        stationAutomationType = null,
        maintenanceNeeded = false,
        flightCategory = FlightCategoryAssessment(
            category = FlightCategory.UNKNOWN,
            ceilingFeetAgl = null,
            visibilityStatuteMiles = null,
            ceilingCategory = null,
            visibilityCategory = null,
            triggerSummary = "Paste or select a METAR or SPECI to inspect.",
        ),
        tokens = emptyList(),
        remarkTokens = emptyList(),
        slotStrip = MetarSlot.entries.map {
            MetarSlotStatus(it, isPresent = false, rawValues = emptyList(), explanation = it.defaultOmittedReason)
        },
    )
}
