package com.geodar.zuluwx.core.parser

import com.geodar.zuluwx.core.parser.model.DecodedToken
import com.geodar.zuluwx.core.parser.model.MetarSlot
import java.util.Locale

internal data class RemarksParseResult(
    val tokens: List<DecodedToken>,
    val stationAutomationType: String?,
    val seaLevelPressureHpa: Double?,
    val exactTemperatureC: Double?,
    val exactDewpointC: Double?,
    val maintenanceNeeded: Boolean,
)

internal object MetarRemarksParser {

    private val SLP_REGEX = Regex("""^SLP(\d{3})$""")
    private val EXACT_TEMP_DEW_REGEX = Regex("""^T([01])(\d{3})(?:([01])(\d{3})|/{4})$""")
    private val SIX_HR_MAX_REGEX = Regex("""^1([01])(\d{3})$""")
    private val SIX_HR_MIN_REGEX = Regex("""^2([01])(\d{3})$""")
    private val TWENTY_FOUR_HR_REGEX = Regex("""^4([01])(\d{3})([01])(\d{3})$""")
    private val PRESSURE_TENDENCY_REGEX = Regex("""^5([0-8])(\d{3})$""")
    private val HOURLY_PRECIP_REGEX = Regex("""^P(\d{4})$""")
    private val MULTI_HR_PRECIP_REGEX = Regex("""^6(\d{4})$""")
    private val DAILY_PRECIP_REGEX = Regex("""^7(\d{4})$""")
    private val SNOW_DEPTH_REGEX = Regex("""^4/(\d{3})$""")
    private val VARIABLE_VALUE_REGEX = Regex("""^(\d+(?:/\d+)?)V(\d+(?:/\d+)?)$""")
    private val VARIABLE_CIG_REGEX = Regex("""^(\d{3})V(\d{3})$""")
    private val PRECIP_BEGIN_END_REGEX = Regex("""^(?:(?:TS|SH|FZ|BL|DR|MI|BC|PR)?(?:DZ|RA|SN|SG|IC|PL|GR|GS|UP|FG)|TS)(?:[BE]\d{2,4})+(?:(?:(?:TS|SH|FZ|BL|DR|MI|BC|PR)?(?:DZ|RA|SN|SG|IC|PL|GR|GS|UP|FG)|TS)(?:[BE]\d{2,4})+)*$""")
    private val PRECIP_EVENT_SEGMENT = Regex("""((?:TS|SH|FZ|BL|DR|MI|BC|PR)?(?:DZ|RA|SN|SG|IC|PL|GR|GS|UP|FG)|TS)((?:[BE]\d{2,4})+)""")
    private val BEGIN_END_PAIR = Regex("""([BE])(\d{2,4})""")
    private val DIRECTION_TOKEN_REGEX = Regex("""^(?:N|NE|E|SE|S|SW|W|NW|ALQDS|OHD|VC|DSNT)(?:-(?:N|NE|E|SE|S|SW|W|NW))*$""")
    private val FRACTION_REGEX = Regex("""^\d+/\d+$""")

    private val SENSOR_FLAGS: Map<String, Pair<String, String>> = mapOf(
        "SLPNO" to ("Sea-Level Pressure Unavailable" to "Sea-level pressure could not be computed at observation time."),
        "RVRNO" to ("RVR Missing" to "Runway Visual Range data should be reported but sensor is unavailable."),
        "PWINO" to ("Present Weather Sensor Offline" to "Automated station's present-weather identifier sensor is inoperative."),
        "PNO" to ("Tipping-Bucket Rain Gauge Offline" to "Station is equipped with a precipitation amount sensor, but it is currently inoperative."),
        "FZRANO" to ("Freezing Rain Sensor Offline" to "Freezing rain sensor is not operating; check temperature and PIREPs carefully."),
        "TSNO" to ("Lightning / Thunderstorm Sensor Offline" to "Automated thunderstorm/lightning detection is unavailable at this station."),
        "VISNO" to ("Secondary Visibility Sensor Offline" to "Visibility sensor at a secondary runway/location is unavailable."),
        "CHINO" to ("Secondary Ceiling Sensor Offline" to "Cloud-height indicator at a secondary runway/location is unavailable."),
    )

    private val CLOUD_REMARK_LEADS: Map<String, Pair<String, String>> = mapOf(
        "ACSL" to (
            "Altocumulus Standing Lenticular" to
                "Standing lenticular clouds indicate strong mountain-wave activity and potential severe rotor/turbulence."
        ),
        "CCSL" to (
            "Cirrocumulus Standing Lenticular" to
                "High-altitude standing lenticular clouds indicate mountain waves aloft."
        ),
        "SCSL" to (
            "Stratocumulus Standing Lenticular" to
                "Low-level standing lenticular clouds indicate mountain-wave turbulence near terrain."
        ),
        "CB" to (
            "Cumulonimbus Remark" to
                "Thunderstorm cloud location and movement reported by observer or sensor."
        ),
        "TCU" to (
            "Towering Cumulus Remark" to
                "Rapidly building convective clouds capable of developing into thunderstorms."
        ),
        "VIRGA" to (
            "Virga" to
                "Precipitation streaks evaporating before reaching the ground; can produce hazardous microburst downdrafts."
        ),
    )

    fun parse(words: List<String>): RemarksParseResult {
        val tokens = mutableListOf<DecodedToken>()
        var automationType: String? = null
        var slpHpa: Double? = null
        var exactTempC: Double? = null
        var exactDewC: Double? = null
        var maintenanceNeeded = false

        var i = 0
        while (i < words.size) {
            val word = words[i]

            // 1. Maintenance indicator '$'
            if (word == "$") {
                maintenanceNeeded = true
                tokens += DecodedToken(
                    id = "RMK:MAINTENANCE_DOLLAR",
                    rawText = "$",
                    label = "ASOS Maintenance Flag",
                    plainMeaning = "Automated weather station requires maintenance; verify sensor readings against nearby stations.",
                    slot = MetarSlot.REMARKS,
                    pilotNote = "FAA exam favorite: '$' at the end of a METAR means the automated system detected a sensor/maintenance check need.",
                    isAlert = true,
                )
                i++
                continue
            }

            // 2. AO1 / AO2
            if (word == "AO1" || word == "AO2") {
                automationType = word
                val meaning = if (word == "AO2") {
                    "Automated station WITH a precipitation discriminator (can distinguish rain vs. snow)."
                } else {
                    "Automated station WITHOUT a precipitation discriminator (cannot distinguish liquid vs. frozen precip)."
                }
                tokens += DecodedToken(
                    id = "RMK:$word",
                    rawText = word,
                    label = "Station Type",
                    plainMeaning = meaning,
                    slot = MetarSlot.REMARKS,
                    mnemonic = "AO2 = '2' types differentiated (has precip discriminator); AO1 = lacks precip discriminator.",
                    pilotNote = "FAA exam rule: AO2 stations have a precipitation discriminator; AO1 stations do not.",
                )
                i++
                continue
            }

            // 3. Peak Wind: PK WND dddff(f)/(hh)mm
            if (word == "PK" && words.getOrNull(i + 1) == "WND" && i + 2 < words.size) {
                val spec = words[i + 2]
                val raw = "PK WND $spec"
                tokens += decodePeakWind(raw, spec)
                i += 3
                continue
            }

            // 4. Wind Shift: WSHFT (hh)mm [FROPA]
            if (word == "WSHFT" && i + 1 < words.size) {
                val timePart = words[i + 1]
                val hasFropa = words.getOrNull(i + 2) == "FROPA"
                val raw = if (hasFropa) "WSHFT $timePart FROPA" else "WSHFT $timePart"
                val formattedTime = formatRemarkTime(timePart)
                val meaning = if (hasFropa) {
                    "Wind shift began at $formattedTime due to a frontal passage (FROPA)."
                } else {
                    "Wind shift began at $formattedTime."
                }
                tokens += DecodedToken(
                    id = if (hasFropa) "RMK:WSHFT_FROPA" else "RMK:WSHFT",
                    rawText = raw,
                    label = "Wind Shift",
                    plainMeaning = meaning,
                    slot = MetarSlot.REMARKS,
                    pilotNote = if (hasFropa) "FROPA confirms a surface front just crossed the airport — expect temperature, wind, and ceiling shifts." else null,
                    isAlert = hasFropa,
                )
                i += if (hasFropa) 3 else 2
                continue
            }

            // 5. Tower / Surface Visibility: TWR VIS <vis> or SFC VIS <vis>
            if ((word == "TWR" || word == "SFC") && words.getOrNull(i + 1) == "VIS" && i + 2 < words.size) {
                val (visString, consumed) = consumeVisibilityValue(words, i + 2)
                val raw = "$word VIS $visString"
                val sourceName = if (word == "TWR") "Control tower" else "Surface sensor/observer"
                tokens += DecodedToken(
                    id = "RMK:${word}_VIS",
                    rawText = raw,
                    label = "$sourceName Visibility",
                    plainMeaning = "$sourceName visibility is $visString SM (differs from prevailing body visibility).",
                    slot = MetarSlot.REMARKS,
                    pilotNote = "Body visibility shows the lower of tower and surface visibility when below 4 SM; remarks report the other value.",
                )
                i += 2 + consumed
                continue
            }

            // 6. Variable or Sector Visibility: VIS 1V3 or VIS N 2
            if (word == "VIS" && i + 1 < words.size) {
                val next = words[i + 1]
                val varMatch = VARIABLE_VALUE_REGEX.matchEntire(next)
                if (varMatch != null) {
                    val raw = "VIS $next"
                    tokens += DecodedToken(
                        id = "RMK:VIS_VAR",
                        rawText = raw,
                        label = "Variable Visibility",
                        plainMeaning = "Prevailing visibility is fluctuating between ${varMatch.groupValues[1]} and ${varMatch.groupValues[2]} SM.",
                        slot = MetarSlot.REMARKS,
                    )
                    i += 2
                    continue
                }
                if (DIRECTION_TOKEN_REGEX.matches(next) && i + 2 < words.size) {
                    val (visVal, consumed) = consumeVisibilityValue(words, i + 2)
                    val raw = "VIS $next $visVal"
                    tokens += DecodedToken(
                        id = "RMK:VIS_SECTOR",
                        rawText = raw,
                        label = "Sector Visibility",
                        plainMeaning = "Visibility in the $next sector is $visVal SM.",
                        slot = MetarSlot.REMARKS,
                    )
                    i += 2 + consumed
                    continue
                }
            }

            // 7. Ceiling remarks: CIG 005V010 or CIG 002 RWY11
            if (word == "CIG" && i + 1 < words.size) {
                val next = words[i + 1]
                val varCig = VARIABLE_CIG_REGEX.matchEntire(next)
                if (varCig != null) {
                    val lowFt = varCig.groupValues[1].toInt() * 100
                    val highFt = varCig.groupValues[2].toInt() * 100
                    val raw = "CIG $next"
                    tokens += DecodedToken(
                        id = "RMK:CIG_VAR",
                        rawText = raw,
                        label = "Variable Ceiling",
                        plainMeaning = "Ceiling height is fluctuating between ${formatFeet(lowFt)} and ${formatFeet(highFt)} ft AGL.",
                        slot = MetarSlot.REMARKS,
                        mathSteps = listOf(
                            "${varCig.groupValues[1]} × 100 = $lowFt ft AGL",
                            "${varCig.groupValues[2]} × 100 = $highFt ft AGL",
                        ),
                    )
                    i += 2
                    continue
                }
                if (next.length == 3 && next.all { it.isDigit() }) {
                    val ft = next.toInt() * 100
                    val loc = words.getOrNull(i + 2)?.takeIf { it.startsWith("RWY") || DIRECTION_TOKEN_REGEX.matches(it) }
                    val raw = if (loc != null) "CIG $next $loc" else "CIG $next"
                    tokens += DecodedToken(
                        id = "RMK:CIG_LOC",
                        rawText = raw,
                        label = "Secondary Ceiling",
                        plainMeaning = "Secondary sensor ceiling is ${formatFeet(ft)} ft AGL${if (loc != null) " at $loc" else ""}.",
                        slot = MetarSlot.REMARKS,
                    )
                    i += if (loc != null) 3 else 2
                    continue
                }
            }

            // 8. Rapid Pressure Change: PRESFR / PRESRR
            if (word == "PRESFR" || word == "PRESRR") {
                val falling = word == "PRESFR"
                tokens += DecodedToken(
                    id = "RMK:$word",
                    rawText = word,
                    label = "Rapid Pressure Change",
                    plainMeaning = if (falling) {
                        "Barometric pressure falling rapidly (at least 0.06 inHg/hr) — approaching trough, front, or storm."
                    } else {
                        "Barometric pressure rising rapidly (at least 0.06 inHg/hr) — often behind a cold frontal passage."
                    },
                    slot = MetarSlot.REMARKS,
                    pilotNote = "Update your altimeter setting frequently; outdated settings in falling pressure put you lower than indicated.",
                    isAlert = falling,
                )
                i++
                continue
            }

            // 9. Sea-Level Pressure: SLPxxx
            val slpMatch = SLP_REGEX.matchEntire(word)
            if (slpMatch != null) {
                val codeDigits = slpMatch.groupValues[1]
                val num = codeDigits.toInt()
                val hpa = if (num < 500) 1000.0 + num / 10.0 else 900.0 + num / 10.0
                val formatted = String.format(Locale.US, "%.1f", hpa)
                val prefixRule = if (num < 500) {
                    "Code $codeDigits is < 500 → prepend '10' → 10$codeDigits"
                } else {
                    "Code $codeDigits is ≥ 500 → prepend '9' → 9$codeDigits"
                }
                slpHpa = hpa
                tokens += DecodedToken(
                    id = "RMK:SLP",
                    rawText = word,
                    label = "Sea-Level Pressure",
                    plainMeaning = "Sea-level barometric pressure is $formatted hPa (mb).",
                    slot = MetarSlot.REMARKS,
                    mnemonic = "Under 500 add '10' (10xx.x hPa); 500 or higher add '9' (9xx.x hPa).",
                    mathSteps = listOf(
                        prefixRule,
                        "Place decimal before final digit → $formatted hPa",
                    ),
                )
                i++
                continue
            }

            // 10. Exact 0.1C Temp & Dewpoint: TsnTTTsnDDD
            val exactMatch = EXACT_TEMP_DEW_REGEX.matchEntire(word)
            if (exactMatch != null) {
                val tSign = if (exactMatch.groupValues[1] == "1") -1.0 else 1.0
                val tRaw = exactMatch.groupValues[2]
                val tempVal = tSign * (tRaw.toInt() / 10.0)
                val tempFmt = formatSignedTenths(tempVal)
                exactTempC = tempVal

                val hasDew = exactMatch.groupValues[3].isNotEmpty()
                val dewVal = if (hasDew) {
                    val dSign = if (exactMatch.groupValues[3] == "1") -1.0 else 1.0
                    dSign * (exactMatch.groupValues[4].toInt() / 10.0)
                } else {
                    null
                }
                exactDewC = dewVal
                val dewFmt = dewVal?.let { formatSignedTenths(it) }

                val steps = buildList {
                    add("Temp sign '${exactMatch.groupValues[1]}' (${if (tSign < 0) "negative" else "positive"}) and '$tRaw' → $tempFmt°C")
                    if (dewVal != null) {
                        add("Dewpoint sign '${exactMatch.groupValues[3]}' (${if (dewVal < 0) "negative" else "positive"}) and '${exactMatch.groupValues[4]}' → $dewFmt°C")
                    } else {
                        add("Dewpoint sensor missing ('////')")
                    }
                }
                tokens += DecodedToken(
                    id = "RMK:EXACT_TEMP",
                    rawText = word,
                    label = "Exact Temp / Dewpoint",
                    plainMeaning = if (dewFmt != null) {
                        "Hourly temperature $tempFmt°C and dewpoint $dewFmt°C to 0.1°C precision."
                    } else {
                        "Hourly temperature $tempFmt°C (exact dewpoint unavailable)."
                    },
                    slot = MetarSlot.REMARKS,
                    mnemonic = "Leading digit after T: 0 = positive (+), 1 = negative (-), followed by tenths of °C.",
                    mathSteps = steps,
                )
                i++
                continue
            }

            // 11. 6-hr Max Temp (1snTTT), 6-hr Min Temp (2snTTT), 24-hr Max/Min (4snTTTsnTTT)
            val max6Match = SIX_HR_MAX_REGEX.matchEntire(word)
            if (max6Match != null) {
                val v = decodeSignedTenths(max6Match.groupValues[1], max6Match.groupValues[2])
                val fmt = formatSignedTenths(v)
                tokens += DecodedToken(
                    id = "RMK:TEMP_6HR_MAX",
                    rawText = word,
                    label = "6-Hour Max Temp",
                    plainMeaning = "6-hour maximum temperature was $fmt°C.",
                    slot = MetarSlot.REMARKS,
                    mathSteps = listOf("Group '1' (6-hr max), sign '${max6Match.groupValues[1]}', '${max6Match.groupValues[2]}' → $fmt°C"),
                )
                i++
                continue
            }

            val min6Match = SIX_HR_MIN_REGEX.matchEntire(word)
            if (min6Match != null) {
                val v = decodeSignedTenths(min6Match.groupValues[1], min6Match.groupValues[2])
                val fmt = formatSignedTenths(v)
                tokens += DecodedToken(
                    id = "RMK:TEMP_6HR_MIN",
                    rawText = word,
                    label = "6-Hour Min Temp",
                    plainMeaning = "6-hour minimum temperature was $fmt°C.",
                    slot = MetarSlot.REMARKS,
                    mathSteps = listOf("Group '2' (6-hr min), sign '${min6Match.groupValues[1]}', '${min6Match.groupValues[2]}' → $fmt°C"),
                )
                i++
                continue
            }

            val maxMin24Match = TWENTY_FOUR_HR_REGEX.matchEntire(word)
            if (maxMin24Match != null) {
                val hi = decodeSignedTenths(maxMin24Match.groupValues[1], maxMin24Match.groupValues[2])
                val lo = decodeSignedTenths(maxMin24Match.groupValues[3], maxMin24Match.groupValues[4])
                val hiFmt = formatSignedTenths(hi)
                val loFmt = formatSignedTenths(lo)
                tokens += DecodedToken(
                    id = "RMK:TEMP_24HR_EXTREMES",
                    rawText = word,
                    label = "24-Hour Temp Extremes",
                    plainMeaning = "24-hour temperature high $hiFmt°C and low $loFmt°C.",
                    slot = MetarSlot.REMARKS,
                    mathSteps = listOf(
                        "24-hr max: sign '${maxMin24Match.groupValues[1]}' + '${maxMin24Match.groupValues[2]}' → $hiFmt°C",
                        "24-hr min: sign '${maxMin24Match.groupValues[3]}' + '${maxMin24Match.groupValues[4]}' → $loFmt°C",
                    ),
                )
                i++
                continue
            }

            // 12. 3-hr Pressure Tendency: 5appp
            val tendencyMatch = PRESSURE_TENDENCY_REGEX.matchEntire(word)
            if (tendencyMatch != null) {
                val code = tendencyMatch.groupValues[1].toInt()
                val rawChange = tendencyMatch.groupValues[2]
                val changeHpa = rawChange.toInt() / 10.0
                val changeFmt = String.format(Locale.US, "%.1f", changeHpa)
                val trendDesc = WeatherLexicon.PRESSURE_TENDENCY_CODES[code] ?: "Pressure tendency"
                tokens += DecodedToken(
                    id = "RMK:PRESSURE_TENDENCY_5",
                    rawText = word,
                    label = "3-Hour Pressure Tendency",
                    plainMeaning = "$trendDesc; 3-hour pressure change of $changeFmt hPa.",
                    slot = MetarSlot.REMARKS,
                    mathSteps = listOf(
                        "Group '5' + tendency code '$code' → $trendDesc",
                        "Change '$rawChange' ÷ 10 → $changeFmt hPa over 3 hours",
                    ),
                )
                i++
                continue
            }

            // 13. Precipitation & Snow Groups: Pxxxx, 6xxxx, 7xxxx, 4/xxx
            val pMatch = HOURLY_PRECIP_REGEX.matchEntire(word)
            if (pMatch != null) {
                val hundredths = pMatch.groupValues[1].toInt()
                val meaning = if (hundredths == 0) {
                    "Trace of liquid-equivalent precipitation (< 0.01 inch) since the last hourly report."
                } else {
                    val inches = String.format(Locale.US, "%.2f", hundredths / 100.0)
                    "$inches inches of liquid-equivalent precipitation since the last hourly report."
                }
                tokens += DecodedToken(
                    id = "RMK:PRECIP_HOURLY",
                    rawText = word,
                    label = "Hourly Precipitation",
                    plainMeaning = meaning,
                    slot = MetarSlot.REMARKS,
                    mathSteps = listOf("${pMatch.groupValues[1]} hundredths of an inch → ${String.format(Locale.US, "%.2f", hundredths / 100.0)} in"),
                )
                i++
                continue
            }

            val p6Match = MULTI_HR_PRECIP_REGEX.matchEntire(word)
            if (p6Match != null) {
                val inches = String.format(Locale.US, "%.2f", p6Match.groupValues[1].toInt() / 100.0)
                tokens += DecodedToken(
                    id = "RMK:PRECIP_3_6HR",
                    rawText = word,
                    label = "3/6-Hour Precipitation",
                    plainMeaning = "$inches inches of precipitation over the past 3 or 6 hours.",
                    slot = MetarSlot.REMARKS,
                )
                i++
                continue
            }

            val p7Match = DAILY_PRECIP_REGEX.matchEntire(word)
            if (p7Match != null) {
                val inches = String.format(Locale.US, "%.2f", p7Match.groupValues[1].toInt() / 100.0)
                tokens += DecodedToken(
                    id = "RMK:PRECIP_24HR",
                    rawText = word,
                    label = "24-Hour Precipitation",
                    plainMeaning = "$inches inches of precipitation over the past 24 hours.",
                    slot = MetarSlot.REMARKS,
                )
                i++
                continue
            }

            val snowMatch = SNOW_DEPTH_REGEX.matchEntire(word)
            if (snowMatch != null) {
                val inches = snowMatch.groupValues[1].toInt()
                tokens += DecodedToken(
                    id = "RMK:SNOW_DEPTH",
                    rawText = word,
                    label = "Snow Depth on Ground",
                    plainMeaning = "$inches inches of total snow/ice depth on the ground.",
                    slot = MetarSlot.REMARKS,
                )
                i++
                continue
            }

            // 14. Hail Size: GR 3/4 or GR 1 3/4 or GR LESS THAN 1/4
            if (word == "GR" && i + 1 < words.size) {
                if (words.getOrNull(i + 1) == "LESS" && words.getOrNull(i + 2) == "THAN" && i + 3 < words.size) {
                    val sz = words[i + 3]
                    val raw = "GR LESS THAN $sz"
                    tokens += DecodedToken(
                        id = "RMK:HAIL_SIZE",
                        rawText = raw,
                        label = "Hailstone Size",
                        plainMeaning = "Largest hailstones measure less than $sz inch in diameter.",
                        slot = MetarSlot.REMARKS,
                        isAlert = true,
                    )
                    i += 4
                    continue
                }
                val (sizeStr, consumed) = consumeVisibilityValue(words, i + 1)
                if (sizeStr.first().isDigit()) {
                    val raw = "GR $sizeStr"
                    tokens += DecodedToken(
                        id = "RMK:HAIL_SIZE",
                        rawText = raw,
                        label = "Hailstone Size",
                        plainMeaning = "Largest hailstones measure $sizeStr inch(es) in diameter.",
                        slot = MetarSlot.REMARKS,
                        isAlert = true,
                    )
                    i += 1 + consumed
                    continue
                }
            }

            // 15. Precip / TS Begin & End: RAB20E45, TSB10E32RAB18
            if (PRECIP_BEGIN_END_REGEX.matches(word)) {
                tokens += decodePrecipBeginEnd(word)
                i++
                continue
            }

            // 16. Lightning remarks: [FRQ|OCNL|CONS] LTG... [DSNT|VC|OHD] [DIR]
            val isLtgFreq = word in setOf("FRQ", "OCNL", "CONS") && words.getOrNull(i + 1)?.startsWith("LTG") == true
            if (isLtgFreq || word.startsWith("LTG")) {
                val (ltgToken, consumed) = consumeLightningRemark(words, i)
                tokens += ltgToken
                i += consumed
                continue
            }

            // 17. Standing Lenticular / Convective / Virga remarks: ACSL, CCSL, SCSL, CB, TCU, VIRGA
            val cloudLead = CLOUD_REMARK_LEADS[word]
            if (cloudLead != null) {
                val parts = mutableListOf(word)
                var cursor = i + 1
                while (cursor < words.size && isCloudLocationModifier(words, cursor)) {
                    parts += words[cursor]
                    cursor++
                }
                val raw = parts.joinToString(" ")
                val extraLoc = parts.drop(1).takeIf { it.isNotEmpty() }?.joinToString(" ")
                tokens += DecodedToken(
                    id = "RMK:$word",
                    rawText = raw,
                    label = cloudLead.first,
                    plainMeaning = if (extraLoc != null) "${cloudLead.first} ($extraLoc): ${cloudLead.second}" else cloudLead.second,
                    slot = MetarSlot.REMARKS,
                    isAlert = word in setOf("ACSL", "CCSL", "SCSL", "CB"),
                )
                i = cursor
                continue
            }

            // 18. Sensor status flags: SLPNO, RVRNO, PWINO, PNO, FZRANO, TSNO, VISNO, CHINO
            val sensorFlag = SENSOR_FLAGS[word]
            if (sensorFlag != null) {
                val loc = if (word in setOf("VISNO", "CHINO")) {
                    words.getOrNull(i + 1)?.takeIf { it.startsWith("RWY") || DIRECTION_TOKEN_REGEX.matches(it) }
                } else {
                    null
                }
                val raw = if (loc != null) "$word $loc" else word
                tokens += DecodedToken(
                    id = "RMK:$word",
                    rawText = raw,
                    label = sensorFlag.first,
                    plainMeaning = if (loc != null) "${sensorFlag.second} (Location: $loc)" else sensorFlag.second,
                    slot = MetarSlot.REMARKS,
                )
                i += if (loc != null) 2 else 1
                continue
            }

            // Fallback remark token so unrecognized remarks remain tappable and readable
            tokens += DecodedToken(
                id = "RMK:OTHER",
                rawText = word,
                label = "Supplemental Remark",
                plainMeaning = "Observer or automated remark group: $word",
                slot = MetarSlot.REMARKS,
            )
            i++
        }

        return RemarksParseResult(
            tokens = tokens,
            stationAutomationType = automationType,
            seaLevelPressureHpa = slpHpa,
            exactTemperatureC = exactTempC,
            exactDewpointC = exactDewC,
            maintenanceNeeded = maintenanceNeeded,
        )
    }

    private fun decodePeakWind(raw: String, spec: String): DecodedToken {
        val parts = spec.split("/")
        val windPart = parts.getOrNull(0).orEmpty()
        val timePart = parts.getOrNull(1).orEmpty()
        val dir = windPart.take(3).toIntOrNull()
        val spd = windPart.drop(3).toIntOrNull()
        val timeFmt = formatRemarkTime(timePart)
        val meaning = if (dir != null && spd != null) {
            "Peak wind of $spd knots from ${String.format(Locale.US, "%03d", dir)}° true recorded at $timeFmt."
        } else {
            "Peak wind remark: $raw"
        }
        return DecodedToken(
            id = "RMK:PK_WND",
            rawText = raw,
            label = "Peak Wind",
            plainMeaning = meaning,
            slot = MetarSlot.REMARKS,
            pilotNote = "Reported whenever peak wind exceeds 25 knots since the last routine METAR.",
            isAlert = (spd ?: 0) >= 30,
        )
    }

    private fun decodePrecipBeginEnd(raw: String): DecodedToken {
        val descriptions = mutableListOf<String>()
        for (segment in PRECIP_EVENT_SEGMENT.findAll(raw)) {
            val wxCode = segment.groupValues[1]
            val wxParsed = WeatherLexicon.parseWeatherToken(wxCode)
            val wxName = wxParsed?.first?.summary ?: wxCode
            val events = BEGIN_END_PAIR.findAll(segment.groupValues[2]).map { pair ->
                val action = if (pair.groupValues[1] == "B") "began" else "ended"
                val time = formatRemarkTime(pair.groupValues[2])
                "$action at $time"
            }.joinToString(" and ")
            descriptions += "$wxName $events"
        }
        return DecodedToken(
            id = "RMK:PRECIP_BEGIN_END",
            rawText = raw,
            label = "Weather Begin / End",
            plainMeaning = descriptions.joinToString("; ") + ".",
            slot = MetarSlot.REMARKS,
            mnemonic = "B = Began, E = Ended, followed by minutes past the hour (or hhmm UTC).",
        )
    }

    private fun consumeLightningRemark(words: List<String>, startIndex: Int): Pair<DecodedToken, Int> {
        var idx = startIndex
        val parts = mutableListOf<String>()
        val freq = when (words[idx]) {
            "FRQ" -> "Frequent (> 6 flashes/min)".also { parts += words[idx]; idx++ }
            "OCNL" -> "Occasional (1–6 flashes/min)".also { parts += words[idx]; idx++ }
            "CONS" -> "Continuous (> 6 flashes/min, nearly constant)".also { parts += words[idx]; idx++ }
            else -> null
        }

        val ltgWord = words.getOrNull(idx).orEmpty()
        parts += ltgWord
        idx++
        val typesSuffix = ltgWord.removePrefix("LTG")
        val ltgTypes = buildList {
            if (typesSuffix.contains("IC")) add("in-cloud (IC)")
            if (typesSuffix.contains("CG")) add("cloud-to-ground (CG)")
            if (typesSuffix.contains("CC")) add("cloud-to-cloud (CC)")
            if (typesSuffix.contains("CA")) add("cloud-to-air (CA)")
        }

        val locParts = mutableListOf<String>()
        while (idx < words.size && (words[idx] in setOf("DSNT", "VC", "OHD", "AND") || DIRECTION_TOKEN_REGEX.matches(words[idx]))) {
            parts += words[idx]
            locParts += when (words[idx]) {
                "DSNT" -> "distant (> 10 SM)"
                "VC" -> "in vicinity (5–10 SM)"
                "OHD" -> "overhead (< 5 SM)"
                else -> words[idx]
            }
            idx++
        }

        val raw = parts.joinToString(" ")
        val meaning = buildString {
            if (freq != null) append("$freq ")
            append("lightning")
            if (ltgTypes.isNotEmpty()) append(" (${ltgTypes.joinToString(", ")})")
            if (locParts.isNotEmpty()) append(" ${locParts.joinToString(" ")}")
            append(".")
        }.replaceFirstChar { it.uppercase() }

        return DecodedToken(
            id = "RMK:LIGHTNING",
            rawText = raw,
            label = "Lightning Activity",
            plainMeaning = meaning,
            slot = MetarSlot.REMARKS,
            isAlert = true,
        ) to (idx - startIndex)
    }

    private fun isCloudLocationModifier(words: List<String>, index: Int): Boolean {
        val w = words[index]
        if (w in setOf("DSNT", "VC", "OHD", "MOV", "AND")) return true
        if (DIRECTION_TOKEN_REGEX.matches(w)) return true
        return false
    }

    private fun consumeVisibilityValue(words: List<String>, startIndex: Int): Pair<String, Int> {
        val first = words[startIndex]
        val second = words.getOrNull(startIndex + 1)
        return if (first.all { it.isDigit() } && second != null && FRACTION_REGEX.matches(second)) {
            "$first $second" to 2
        } else {
            first to 1
        }
    }

    private fun decodeSignedTenths(signDigit: String, digits: String): Double {
        val sign = if (signDigit == "1") -1.0 else 1.0
        return sign * (digits.toInt() / 10.0)
    }

    private fun formatSignedTenths(value: Double): String {
        val formatted = String.format(Locale.US, "%.1f", value)
        return if (value > 0) "+$formatted" else formatted
    }

    private fun formatRemarkTime(digits: String): String = when (digits.length) {
        2 -> ":${digits}Z past the hour"
        4 -> "${digits.take(2)}:${digits.drop(2)}Z"
        else -> "${digits}Z"
    }

    private fun formatFeet(feet: Int): String = String.format(Locale.US, "%,d", feet)
}
