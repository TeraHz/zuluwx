package com.geodar.zuluwx.core.parser

import com.geodar.zuluwx.core.parser.model.DecodedToken
import com.geodar.zuluwx.core.parser.model.DecodedWeatherReport
import com.geodar.zuluwx.core.parser.model.FlightCategory
import com.geodar.zuluwx.core.parser.model.LowLevelWindShear
import com.geodar.zuluwx.core.parser.model.ParsedAdvisory
import com.geodar.zuluwx.core.parser.model.ParsedPirep
import com.geodar.zuluwx.core.parser.model.ParsedTaf
import com.geodar.zuluwx.core.parser.model.ParsedWindsAloft
import com.geodar.zuluwx.core.parser.model.SkyCoverage
import com.geodar.zuluwx.core.parser.model.SkyLayer
import com.geodar.zuluwx.core.parser.model.TafChangeType
import com.geodar.zuluwx.core.parser.model.TafPeriod
import com.geodar.zuluwx.core.parser.model.VisibilityInfo
import com.geodar.zuluwx.core.parser.model.WeatherPhenomenon
import com.geodar.zuluwx.core.parser.model.WeatherProductType
import com.geodar.zuluwx.core.parser.model.WindInfo
import com.geodar.zuluwx.core.parser.model.WindsAloftLevel
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object TafParser {

    private val STATION_REGEX = Regex("""^[A-Z][A-Z0-9]{3}$""")
    private val ISSUE_TIME_REGEX = Regex("""^(\d{2})(\d{2})(\d{2})Z$""")
    private val VALID_WINDOW_REGEX = Regex("""^(\d{2})(\d{2})/(\d{2})(\d{2})$""")
    private val FM_REGEX = Regex("""^FM(\d{2})(\d{2})(\d{2})$""")
    private val PROB_REGEX = Regex("""^PROB(30|40)$""")
    private val WIND_REGEX = Regex("""^(VRB|\d{3})(\d{2,3})(?:G(\d{2,3}))?(KT|MPS)$""")
    private val WS_REGEX = Regex("""^WS(\d{3})/(\d{3})(\d{2,3})KT$""")
    private val WHOLE_INT_REGEX = Regex("""^\d+$""")
    private val FRAC_SM_REGEX = Regex("""^(\d+)/(\d+)SM$""")
    private val VIS_SM_REGEX = Regex("""^([MP])?(\d+)(?:/(\d+))?SM$""")
    private val METERS_REGEX = Regex("""^\d{4}$""")
    private val SKY_CLEAR_CODES = setOf("SKC", "CLR", "NSC")
    private val SKY_LAYER_REGEX = Regex("""^(FEW|SCT|BKN|OVC)(\d{3})(CB|TCU)?$""")
    private val VV_REGEX = Regex("""^VV(\d{3})$""")

    fun parse(rawInput: String): ParsedTaf {
        val cleaned = rawInput.trim().trimEnd('=').replace(Regex("""\s+"""), " ")
        if (cleaned.isBlank()) {
            return ParsedTaf(
                rawText = "",
                station = null,
                isAmended = false,
                isCorrected = false,
                issueDay = null,
                issueHourUtc = null,
                issueMinuteUtc = null,
                validFromDay = null,
                validFromHourUtc = null,
                validToDay = null,
                validToHourUtc = null,
                periods = emptyList(),
                tokens = emptyList(),
            )
        }

        val words = cleaned.split(" ")
        val headerTokens = mutableListOf<DecodedToken>()
        var idx = 0
        var isAmended = false
        var isCorrected = false
        var station: String? = null
        var issueDay: Int? = null
        var issueHour: Int? = null
        var issueMin: Int? = null
        var validFromDay: Int? = null
        var validFromHour: Int? = null
        var validToDay: Int? = null
        var validToHour: Int? = null

        while (idx < words.size) {
            val w = words[idx]
            if (w == "TAF") {
                headerTokens += DecodedToken(
                    id = "TAF:TYPE",
                    rawText = w,
                    label = "Terminal Aerodrome Forecast",
                    plainMeaning = "24- or 30-hour forecast of meteorological conditions within 5 statute miles of the airport center.",
                )
                idx++
                continue
            }
            if (w == "AMD") {
                isAmended = true
                headerTokens += DecodedToken(
                    id = "TAF:AMD",
                    rawText = w,
                    label = "Amended Forecast",
                    plainMeaning = "Amended TAF issued because conditions changed or are expected to differ significantly from the prior forecast.",
                )
                idx++
                continue
            }
            if (w == "COR") {
                isCorrected = true
                headerTokens += DecodedToken(
                    id = "TAF:COR",
                    rawText = w,
                    label = "Corrected Forecast",
                    plainMeaning = "Corrected TAF fixing a typographical or formatting error.",
                )
                idx++
                continue
            }
            if (station == null && STATION_REGEX.matches(w) && !ISSUE_TIME_REGEX.matches(w)) {
                station = w
                headerTokens += DecodedToken(
                    id = "STATION:ICAO",
                    rawText = w,
                    label = "Forecast Station",
                    plainMeaning = "TAF applies to the 5 SM radius surrounding $w.",
                )
                idx++
                continue
            }
            val issueMatch = ISSUE_TIME_REGEX.matchEntire(w)
            if (issueMatch != null && issueDay == null) {
                issueDay = issueMatch.groupValues[1].toInt()
                issueHour = issueMatch.groupValues[2].toInt()
                issueMin = issueMatch.groupValues[3].toInt()
                headerTokens += DecodedToken(
                    id = "TAF:ISSUED",
                    rawText = w,
                    label = "Issue Time (UTC)",
                    plainMeaning = "Forecast issued on day $issueDay at ${String.format(Locale.US, "%02d:%02d", issueHour, issueMin)}Z.",
                )
                idx++
                continue
            }
            val validMatch = VALID_WINDOW_REGEX.matchEntire(w)
            if (validMatch != null && validFromDay == null) {
                validFromDay = validMatch.groupValues[1].toInt()
                validFromHour = validMatch.groupValues[2].toInt()
                validToDay = validMatch.groupValues[3].toInt()
                validToHour = validMatch.groupValues[4].toInt()
                headerTokens += DecodedToken(
                    id = "TAF:VALID_WINDOW",
                    rawText = w,
                    label = "Forecast Valid Period",
                    plainMeaning = "Valid from day $validFromDay at ${String.format(Locale.US, "%02d:00Z", validFromHour)} until day $validToDay at ${String.format(Locale.US, "%02d:00Z", validToHour)}.",
                )
                idx++
                break
            }
            break
        }

        // Split remaining words into forecast change groups
        data class RawSegment(
            val type: TafChangeType,
            val header: String,
            val startDay: Int?,
            val startHour: Int?,
            val startMin: Int,
            val endDay: Int?,
            val endHour: Int?,
            val bodyWords: MutableList<String> = mutableListOf(),
        )

        val segments = mutableListOf<RawSegment>()
        var current = RawSegment(
            type = TafChangeType.INITIAL,
            header = "INITIAL",
            startDay = validFromDay,
            startHour = validFromHour,
            startMin = 0,
            endDay = validToDay,
            endHour = validToHour,
        )

        while (idx < words.size) {
            val w = words[idx]
            val fmMatch = FM_REGEX.matchEntire(w)
            if (fmMatch != null) {
                if (current.bodyWords.isNotEmpty() || current.type != TafChangeType.INITIAL) {
                    segments += current
                }
                current = RawSegment(
                    type = TafChangeType.FM,
                    header = w,
                    startDay = fmMatch.groupValues[1].toInt(),
                    startHour = fmMatch.groupValues[2].toInt(),
                    startMin = fmMatch.groupValues[3].toInt(),
                    endDay = validToDay,
                    endHour = validToHour,
                )
                idx++
                continue
            }

            if ((w == "BECMG" || w == "TEMPO") && idx + 1 < words.size && VALID_WINDOW_REGEX.matches(words[idx + 1])) {
                if (current.bodyWords.isNotEmpty() || current.type != TafChangeType.INITIAL) {
                    segments += current
                }
                val win = VALID_WINDOW_REGEX.matchEntire(words[idx + 1])!!
                val type = if (w == "BECMG") TafChangeType.BECMG else TafChangeType.TEMPO
                current = RawSegment(
                    type = type,
                    header = "$w ${words[idx + 1]}",
                    startDay = win.groupValues[1].toInt(),
                    startHour = win.groupValues[2].toInt(),
                    startMin = 0,
                    endDay = win.groupValues[3].toInt(),
                    endHour = win.groupValues[4].toInt(),
                )
                idx += 2
                continue
            }

            val probMatch = PROB_REGEX.matchEntire(w)
            if (probMatch != null) {
                val hasTempo = words.getOrNull(idx + 1) == "TEMPO"
                val winTokenIdx = if (hasTempo) idx + 2 else idx + 1
                val winMatch = words.getOrNull(winTokenIdx)?.let { VALID_WINDOW_REGEX.matchEntire(it) }
                if (winMatch != null) {
                    if (current.bodyWords.isNotEmpty() || current.type != TafChangeType.INITIAL) {
                        segments += current
                    }
                    val type = if (probMatch.groupValues[1] == "30") TafChangeType.PROB30 else TafChangeType.PROB40
                    val hdr = if (hasTempo) "$w TEMPO ${words[winTokenIdx]}" else "$w ${words[winTokenIdx]}"
                    current = RawSegment(
                        type = type,
                        header = hdr,
                        startDay = winMatch.groupValues[1].toInt(),
                        startHour = winMatch.groupValues[2].toInt(),
                        startMin = 0,
                        endDay = winMatch.groupValues[3].toInt(),
                        endHour = winMatch.groupValues[4].toInt(),
                    )
                    idx = winTokenIdx + 1
                    continue
                }
            }

            current.bodyWords += w
            idx++
        }
        if (current.bodyWords.isNotEmpty() || segments.isEmpty()) {
            segments += current
        }

        // Resolve periods with FAA FM / BECMG / TEMPO inheritance semantics
        var baselineVis: VisibilityInfo? = null
        var baselineSky: List<SkyLayer> = emptyList()

        val allTokens = mutableListOf<DecodedToken>().apply { addAll(headerTokens) }
        val parsedPeriods = segments.mapIndexed { segIndex, seg ->
            // Narrow FM end times to the next FM group's start if one follows
            val nextFm = segments.drop(segIndex + 1).firstOrNull { it.type == TafChangeType.FM }
            val resolvedEndDay = if ((seg.type == TafChangeType.INITIAL || seg.type == TafChangeType.FM) && nextFm != null) {
                nextFm.startDay
            } else {
                seg.endDay
            }
            val resolvedEndHour = if ((seg.type == TafChangeType.INITIAL || seg.type == TafChangeType.FM) && nextFm != null) {
                nextFm.startHour
            } else {
                seg.endHour
            }

            val periodTokens = mutableListOf<DecodedToken>()
            if (seg.type != TafChangeType.INITIAL) {
                periodTokens += DecodedToken(
                    id = "TAF:${seg.type.name}",
                    rawText = seg.header,
                    label = seg.type.label,
                    plainMeaning = "${seg.type.label} (${seg.header}): ${seg.type.ruleSummary}",
                    pilotNote = seg.type.ruleSummary,
                )
            }

            var wind: WindInfo? = null
            var vis: VisibilityInfo? = null
            var isNsw = false
            val weather = mutableListOf<WeatherPhenomenon>()
            val sky = mutableListOf<SkyLayer>()
            var ws: LowLevelWindShear? = null

            var bIdx = 0
            while (bIdx < seg.bodyWords.size) {
                val bw = seg.bodyWords[bIdx]

                val windMatch = WIND_REGEX.matchEntire(bw)
                if (windMatch != null && wind == null) {
                    val dirStr = windMatch.groupValues[1]
                    val spdRaw = windMatch.groupValues[2].toInt()
                    val gustRaw = windMatch.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()
                    val unit = windMatch.groupValues[4]
                    val mult = if (unit == "MPS") 1.943844 else 1.0
                    val spdKt = (spdRaw * mult).roundToInt()
                    val gustKt = gustRaw?.let { (it * mult).roundToInt() }
                    val calm = dirStr == "000" && spdRaw == 0
                    val vrb = dirStr == "VRB"
                    val dir = if (calm || vrb) null else dirStr.toInt()
                    wind = WindInfo(bw, calm, vrb, dir, spdKt, gustKt, unit, spdRaw, gustRaw)
                    periodTokens += DecodedToken(
                        id = "TAF:WIND",
                        rawText = bw,
                        label = "Forecast Wind",
                        plainMeaning = when {
                            calm -> "Forecast winds calm."
                            vrb -> "Forecast variable wind at $spdKt kt${gustKt?.let { ", gusts $it kt" }.orEmpty()}."
                            else -> "Forecast wind ${String.format(Locale.US, "%03d", dir)}° true at $spdKt kt${gustKt?.let { ", gusts $it kt" }.orEmpty()}."
                        },
                        isAlert = (gustKt ?: spdKt) >= 25,
                    )
                    bIdx++
                    continue
                }

                if (WHOLE_INT_REGEX.matches(bw) && bIdx + 1 < seg.bodyWords.size && FRAC_SM_REGEX.matches(seg.bodyWords[bIdx + 1])) {
                    val frac = FRAC_SM_REGEX.matchEntire(seg.bodyWords[bIdx + 1])!!
                    val sm = bw.toInt() + frac.groupValues[1].toDouble() / frac.groupValues[2].toDouble().coerceAtLeast(1.0)
                    val comb = "$bw ${seg.bodyWords[bIdx + 1]}"
                    vis = VisibilityInfo(comb, sm)
                    periodTokens += DecodedToken(
                        id = "TAF:VIS",
                        rawText = comb,
                        label = "Forecast Visibility",
                        plainMeaning = "Forecast prevailing visibility $comb.",
                        isAlert = sm < 3.0,
                    )
                    bIdx += 2
                    continue
                }

                val visMatch = VIS_SM_REGEX.matchEntire(bw)
                if (visMatch != null) {
                    val pref = visMatch.groupValues[1]
                    val num = visMatch.groupValues[2].toDouble()
                    val den = visMatch.groupValues[3]
                    val sm = if (den.isNotEmpty()) num / den.toDouble().coerceAtLeast(1.0) else num
                    val actualSm = if (pref == "P" && sm >= 6.0) 7.0 else sm
                    vis = VisibilityInfo(bw, actualSm, isLessThan = pref == "M", isGreaterThan = pref == "P")
                    val text = if (bw == "P6SM") "Forecast visibility greater than 6 SM (unrestricted in US TAFs)." else "Forecast visibility $bw."
                    periodTokens += DecodedToken(
                        id = "TAF:VIS",
                        rawText = bw,
                        label = "Forecast Visibility",
                        plainMeaning = text,
                        mnemonic = if (bw == "P6SM") "P6SM = Plus 6 Statute Miles (highest visibility value forecast in US TAFs)." else null,
                        isAlert = actualSm < 3.0,
                    )
                    bIdx++
                    continue
                }

                if (bw == "CAVOK") {
                    vis = VisibilityInfo(bw, 10.0, isGreaterThan = true, meters = 10000, isCavok = true)
                    sky += SkyLayer(bw, SkyCoverage.CAVOK, null)
                    periodTokens += DecodedToken(
                        id = "VIS:CAVOK",
                        rawText = bw,
                        label = "CAVOK",
                        plainMeaning = "Forecast visibility ≥ 10 km, no cloud below 5,000 ft AGL, no CB/TCU, and no significant weather.",
                    )
                    bIdx++
                    continue
                }

                if (METERS_REGEX.matches(bw) && vis == null) {
                    val m = bw.toInt()
                    val sm = if (m == 9999) 7.0 else m / 1609.344
                    vis = VisibilityInfo(bw, sm, isGreaterThan = m == 9999, meters = m)
                    periodTokens += DecodedToken(
                        id = "TAF:VIS_M",
                        rawText = bw,
                        label = "Forecast Visibility",
                        plainMeaning = if (m == 9999) "Forecast visibility ≥ 10 km." else "Forecast visibility $m meters.",
                    )
                    bIdx++
                    continue
                }

                if (bw == "NSW") {
                    isNsw = true
                    periodTokens += DecodedToken(
                        id = "TAF:NSW",
                        rawText = bw,
                        label = "No Significant Weather",
                        plainMeaning = "Previously forecast precipitation or obscuration ends.",
                        mnemonic = "NSW = No Significant Weather (explicitly cancels weather from an earlier TAF group).",
                    )
                    bIdx++
                    continue
                }

                if (bw in SKY_CLEAR_CODES) {
                    val cov = SkyCoverage.valueOf(bw)
                    sky += SkyLayer(bw, cov, null)
                    periodTokens += DecodedToken(
                        id = "SKY:$bw",
                        rawText = bw,
                        label = "Forecast Sky",
                        plainMeaning = "Forecast sky clear ($bw).",
                    )
                    bIdx++
                    continue
                }

                val skyMatch = SKY_LAYER_REGEX.matchEntire(bw)
                if (skyMatch != null) {
                    val cov = SkyCoverage.valueOf(skyMatch.groupValues[1])
                    val ft = skyMatch.groupValues[2].toInt() * 100
                    val conv = skyMatch.groupValues[3].takeIf { it.isNotEmpty() }
                    sky += SkyLayer(bw, cov, ft, conv)
                    periodTokens += DecodedToken(
                        id = "SKY:${cov.name}",
                        rawText = bw,
                        label = "Forecast Sky (AGL)",
                        plainMeaning = "Forecast ${cov.name} at ${String.format(Locale.US, "%,d", ft)} ft AGL${conv?.let { " ($it)" }.orEmpty()}.",
                        pilotNote = "Note: CB is the only cloud type forecast in US TAF sky groups.",
                        isAlert = conv != null || (cov.isCeiling && ft < 1000),
                    )
                    bIdx++
                    continue
                }

                val vvMatch = VV_REGEX.matchEntire(bw)
                if (vvMatch != null) {
                    val ft = vvMatch.groupValues[1].toInt() * 100
                    sky += SkyLayer(bw, SkyCoverage.VV, ft)
                    periodTokens += DecodedToken(
                        id = "SKY:VV",
                        rawText = bw,
                        label = "Forecast Vertical Visibility",
                        plainMeaning = "Forecast indefinite ceiling $ft ft AGL.",
                        isAlert = ft < 1000,
                    )
                    bIdx++
                    continue
                }

                val wsMatch = WS_REGEX.matchEntire(bw)
                if (wsMatch != null) {
                    val hFt = wsMatch.groupValues[1].toInt() * 100
                    val wDir = wsMatch.groupValues[2].toInt()
                    val wSpd = wsMatch.groupValues[3].toInt()
                    ws = LowLevelWindShear(bw, hFt, wDir, wSpd)
                    periodTokens += DecodedToken(
                        id = "TAF:LLWS",
                        rawText = bw,
                        label = "Low-Level Wind Shear",
                        plainMeaning = "Non-convective low-level wind shear at ${String.format(Locale.US, "%,d", hFt)} ft AGL: wind ${String.format(Locale.US, "%03d", wDir)}° true at $wSpd kt.",
                        mathSteps = listOf(
                            "WS${wsMatch.groupValues[1]} → ${wsMatch.groupValues[1]} × 100 = $hFt ft AGL",
                            "Wind at shear level: ${String.format(Locale.US, "%03d", wDir)}° true at $wSpd kt",
                        ),
                        isAlert = true,
                    )
                    bIdx++
                    continue
                }

                val wxPair = WeatherLexicon.parseWeatherToken(bw, slot = null)
                if (wxPair != null) {
                    weather += wxPair.first
                    periodTokens += wxPair.second
                    bIdx++
                    continue
                }

                periodTokens += DecodedToken(
                    id = "TAF:OTHER",
                    rawText = bw,
                    label = "TAF Element",
                    plainMeaning = "Supplemental forecast group: $bw",
                )
                bIdx++
            }

            // Update or inherit baseline according to FAA TAF rules
            val effectiveVis: VisibilityInfo?
            val effectiveSky: List<SkyLayer>
            when (seg.type) {
                TafChangeType.INITIAL, TafChangeType.FM -> {
                    baselineVis = vis
                    baselineSky = sky
                    effectiveVis = baselineVis
                    effectiveSky = baselineSky
                }
                TafChangeType.BECMG -> {
                    if (vis != null) baselineVis = vis
                    if (sky.isNotEmpty()) baselineSky = sky
                    effectiveVis = baselineVis
                    effectiveSky = baselineSky
                }
                TafChangeType.TEMPO, TafChangeType.PROB30, TafChangeType.PROB40 -> {
                    effectiveVis = vis ?: baselineVis
                    effectiveSky = if (sky.isNotEmpty()) sky else baselineSky
                }
            }

            val effCat = MetarParser.assessFlightCategory(effectiveVis?.statuteMiles, effectiveSky).category
            allTokens += periodTokens

            TafPeriod(
                changeType = seg.type,
                rawHeader = seg.header,
                rawText = (listOfNotNull(seg.header.takeIf { seg.type != TafChangeType.INITIAL }) + seg.bodyWords).joinToString(" "),
                startDay = seg.startDay,
                startHourUtc = seg.startHour,
                startMinuteUtc = seg.startMin,
                endDay = resolvedEndDay,
                endHourUtc = resolvedEndHour,
                wind = wind,
                visibility = vis,
                isNsw = isNsw,
                weather = weather,
                skyLayers = sky,
                windShear = ws,
                effectiveFlightCategory = effCat,
                tokens = periodTokens,
            )
        }

        return ParsedTaf(
            rawText = cleaned,
            station = station,
            isAmended = isAmended,
            isCorrected = isCorrected,
            issueDay = issueDay,
            issueHourUtc = issueHour,
            issueMinuteUtc = issueMin,
            validFromDay = validFromDay,
            validFromHourUtc = validFromHour,
            validToDay = validToDay,
            validToHourUtc = validToHour,
            periods = parsedPeriods,
            tokens = allTokens,
        )
    }

    fun formatWindowLabel(
        referenceInstant: Instant,
        fromDay: Int,
        fromHourUtc: Int,
        fromMinuteUtc: Int = 0,
        toDay: Int?,
        toHourUtc: Int?,
        zoneId: ZoneId,
        useZulu: Boolean,
    ): String {
        val refUtc = referenceInstant.atZone(ZoneOffset.UTC)
        val startUtc = resolveDayHourUtc(refUtc, fromDay, fromHourUtc, fromMinuteUtc)
        val endUtc = if (toDay != null && toHourUtc != null) {
            resolveDayHourUtc(startUtc, toDay, toHourUtc, 0)
        } else {
            null
        }

        return if (useZulu) {
            val fmt = DateTimeFormatter.ofPattern("dd HH:mm'Z'", Locale.US)
            if (endUtc != null) "${startUtc.format(fmt)} – ${endUtc.format(fmt)}" else startUtc.format(fmt)
        } else {
            val fmt = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.US)
            val startLocal = startUtc.withZoneSameInstant(zoneId)
            if (endUtc != null) {
                val endLocal = endUtc.withZoneSameInstant(zoneId)
                "${startLocal.format(fmt)} – ${endLocal.format(fmt)}"
            } else {
                startLocal.format(fmt)
            }
        }
    }

    private fun resolveDayHourUtc(
        anchorUtc: ZonedDateTime,
        dayOfMonth: Int,
        hourUtc: Int,
        minuteUtc: Int,
    ): ZonedDateTime {
        val extraDay = if (hourUtc == 24) 1L else 0L
        val normHour = if (hourUtc == 24) 0 else hourUtc.coerceIn(0, 23)

        val candidates = listOf(
            anchorUtc.minusMonths(1),
            anchorUtc,
            anchorUtc.plusMonths(1),
        ).mapNotNull { monthBase ->
            val maxDay = monthBase.toLocalDate().lengthOfMonth()
            if (dayOfMonth in 1..maxDay) {
                monthBase.withDayOfMonth(dayOfMonth)
                    .withHour(normHour)
                    .withMinute(minuteUtc.coerceIn(0, 59))
                    .withSecond(0)
                    .withNano(0)
                    .plusDays(extraDay)
            } else {
                null
            }
        }

        return candidates.minByOrNull {
            kotlin.math.abs(it.toEpochSecond() - anchorUtc.toEpochSecond())
        } ?: anchorUtc
    }
}

object PirepParser {

    private val FIELD_SPLIT_REGEX = Regex("""(?=/(?:OV|TM|FL|TP|SK|WX|TA|WV|TB|IC|RM)(?:\s|\d|$))""")
    private val RADIAL_DIST_REGEX = Regex("""^([A-Z0-9]{3,4})(\d{3})(\d{3})$""")

    fun parse(rawInput: String): ParsedPirep {
        val cleaned = rawInput.trim().trimEnd('=').replace(Regex("""\s+"""), " ")
        if (cleaned.isBlank()) {
            return ParsedPirep(
                rawText = "",
                isUrgent = false,
                stationContext = null,
                locationRaw = null,
                locationSummary = null,
                timeUtcRaw = null,
                altitudeRaw = null,
                altitudeFeetMsl = null,
                aircraftType = null,
                skySummary = null,
                weatherSummary = null,
                temperatureC = null,
                windSummary = null,
                turbulenceSummary = null,
                icingSummary = null,
                remarksSummary = null,
                tokens = emptyList(),
            )
        }

        val parts = cleaned.split(FIELD_SPLIT_REGEX).map { it.trim() }.filter { it.isNotEmpty() }
        val tokens = mutableListOf<DecodedToken>()

        var isUrgent = false
        var stationContext: String? = null
        var locationRaw: String? = null
        var locationSummary: String? = null
        var timeRaw: String? = null
        var altitudeRaw: String? = null
        var altitudeMsl: Int? = null
        var aircraftType: String? = null
        var skySummary: String? = null
        var wxSummary: String? = null
        var tempC: Int? = null
        var windSummary: String? = null
        var turbSummary: String? = null
        var icingSummary: String? = null
        var rmkSummary: String? = null

        val headerWords = if (!parts.first().startsWith("/")) parts.first().split(" ") else emptyList()
        for (hw in headerWords) {
            when {
                hw == "UUA" -> {
                    isUrgent = true
                    tokens += DecodedToken(
                        id = "PIREP:UUA",
                        rawText = hw,
                        label = "Urgent PIREP",
                        plainMeaning = "Urgent Pilot Report — issued for severe/extreme icing or turbulence, LLWS ±10 kt, hail, tornadoes, or volcanic ash.",
                        isAlert = true,
                    )
                }
                hw == "UA" -> {
                    tokens += DecodedToken(
                        id = "PIREP:UA",
                        rawText = hw,
                        label = "Routine PIREP",
                        plainMeaning = "Routine Pilot Weather Report observed in flight.",
                    )
                }
                hw.length in 3..4 && hw.all { it.isLetterOrDigit() } -> {
                    stationContext = hw
                    tokens += DecodedToken(
                        id = "PIREP:STATION",
                        rawText = hw,
                        label = "Reporting Facility",
                        plainMeaning = "Accountability station ($hw) logging the pilot report.",
                    )
                }
            }
        }

        val slashFields = if (headerWords.isNotEmpty()) parts.drop(1) else parts
        for (field in slashFields) {
            val tag = field.drop(1).take(2)
            val value = field.drop(3).trim()
            when (tag) {
                "OV" -> {
                    locationRaw = value
                    val rd = RADIAL_DIST_REGEX.matchEntire(value.substringBefore(" "))
                    locationSummary = if (rd != null) {
                        val fix = rd.groupValues[1]
                        val radial = rd.groupValues[2]
                        val distNm = rd.groupValues[3].toInt()
                        "$distNm NM on the $radial° magnetic radial from $fix"
                    } else if (value == "OVERHEAD" || value.length in 3..4) {
                        "Overhead $value"
                    } else {
                        "Location: $value"
                    }
                    tokens += DecodedToken(
                        id = "PIREP:OV",
                        rawText = field,
                        label = "Location (/OV)",
                        plainMeaning = locationSummary,
                        mnemonic = "Format FIXrrrddd = NAVAID/Fix + 3-digit magnetic radial + 3-digit distance in NM.",
                    )
                }
                "TM" -> {
                    timeRaw = value
                    val fmt = if (value.length == 4) "${value.take(2)}:${value.drop(2)}Z" else "${value}Z"
                    tokens += DecodedToken(
                        id = "PIREP:TM",
                        rawText = field,
                        label = "Time Observed (/TM)",
                        plainMeaning = "Observed at $fmt (UTC).",
                    )
                }
                "FL" -> {
                    altitudeRaw = value
                    val digits = value.toIntOrNull()
                    altitudeMsl = digits?.times(100)
                    val meaning = when {
                        altitudeMsl != null -> "Flight altitude ${String.format(Locale.US, "%,d", altitudeMsl)} ft MSL (Mean Sea Level)."
                        value.startsWith("DURC") || value.startsWith("DURGC") -> "Observed during climb ($value)."
                        value.startsWith("DURD") || value.startsWith("DURGD") -> "Observed during descent ($value)."
                        else -> "Altitude unknown or unspecified ($value)."
                    }
                    tokens += DecodedToken(
                        id = "PIREP:FL",
                        rawText = field,
                        label = "Altitude (/FL — MSL)",
                        plainMeaning = meaning,
                        pilotNote = "FAA exam trap: PIREP altitudes (/FL and /SK cloud bases/tops) are ALWAYS in feet MSL, whereas METAR cloud layers are AGL.",
                    )
                }
                "TP" -> {
                    aircraftType = value
                    tokens += DecodedToken(
                        id = "PIREP:TP",
                        rawText = field,
                        label = "Aircraft Type (/TP)",
                        plainMeaning = "Reported by aircraft type $value.",
                        pilotNote = "Always weigh turbulence and icing reports relative to aircraft size — light chop in a heavy jet may be severe in a light trainer.",
                    )
                }
                "SK" -> {
                    skySummary = decodePirepSky(value)
                    tokens += DecodedToken(
                        id = "PIREP:SK",
                        rawText = field,
                        label = "Sky Layers (/SK — MSL)",
                        plainMeaning = skySummary,
                        pilotNote = "All PIREP cloud bases and tops are reported in feet MSL.",
                    )
                }
                "WX" -> {
                    wxSummary = "Flight weather / visibility: $value"
                    tokens += DecodedToken(
                        id = "PIREP:WX",
                        rawText = field,
                        label = "Flight Weather (/WX)",
                        plainMeaning = wxSummary,
                    )
                }
                "TA" -> {
                    val cleanTemp = value.substringBefore(" ")
                    tempC = if (cleanTemp.startsWith("M")) {
                        cleanTemp.drop(1).toIntOrNull()?.unaryMinus()
                    } else {
                        cleanTemp.removePrefix("+").toIntOrNull()
                    }
                    tokens += DecodedToken(
                        id = "PIREP:TA",
                        rawText = field,
                        label = "Outside Air Temp (/TA)",
                        plainMeaning = if (tempC != null) "Ambient air temperature at flight altitude: $tempC°C." else "Air temperature: $value.",
                        pilotNote = "Structural clear/mixed icing is typically worst between 0°C and -10°C in visible moisture.",
                    )
                }
                "WV" -> {
                    windSummary = "Wind aloft: $value"
                    tokens += DecodedToken(
                        id = "PIREP:WV",
                        rawText = field,
                        label = "Wind Velocity (/WV)",
                        plainMeaning = windSummary,
                    )
                }
                "TB" -> {
                    val severe = value.contains("SEV") || value.contains("EXTRM")
                    turbSummary = expandTurbulence(value)
                    tokens += DecodedToken(
                        id = "PIREP:TB",
                        rawText = field,
                        label = "Turbulence (/TB)",
                        plainMeaning = turbSummary,
                        isAlert = severe || value.contains("MOD"),
                    )
                }
                "IC" -> {
                    val hasIce = !value.startsWith("NEG")
                    icingSummary = expandIcing(value)
                    tokens += DecodedToken(
                        id = "PIREP:IC",
                        rawText = field,
                        label = "Airframe Icing (/IC)",
                        plainMeaning = icingSummary,
                        isAlert = hasIce,
                    )
                }
                "RM" -> {
                    rmkSummary = value
                    tokens += DecodedToken(
                        id = "PIREP:RM",
                        rawText = field,
                        label = "Pilot Remarks (/RM)",
                        plainMeaning = "Pilot plain-language remarks: $value.",
                        isAlert = value.contains("LLWS") || value.contains("SEV") || value.contains("TORNADO"),
                    )
                }
            }
        }

        return ParsedPirep(
            rawText = cleaned,
            isUrgent = isUrgent,
            stationContext = stationContext,
            locationRaw = locationRaw,
            locationSummary = locationSummary,
            timeUtcRaw = timeRaw,
            altitudeRaw = altitudeRaw,
            altitudeFeetMsl = altitudeMsl,
            aircraftType = aircraftType,
            skySummary = skySummary,
            weatherSummary = wxSummary,
            temperatureC = tempC,
            windSummary = windSummary,
            turbulenceSummary = turbSummary,
            icingSummary = icingSummary,
            remarksSummary = rmkSummary,
            tokens = tokens,
        )
    }

    private fun decodePirepSky(value: String): String {
        return value.split("/").joinToString("; ") { layer ->
            val clean = layer.trim()
            val baseMatch = Regex("""^(FEW|SCT|BKN|OVC|IMC)(\d{3})(?:-TOP(\d{3}|UNKN))?$""").matchEntire(clean)
            if (baseMatch != null) {
                val cov = baseMatch.groupValues[1]
                val baseFt = baseMatch.groupValues[2].toInt() * 100
                val topRaw = baseMatch.groupValues[3]
                val topPart = when {
                    topRaw == "UNKN" -> ", tops unknown"
                    topRaw.isNotEmpty() -> ", tops ${String.format(Locale.US, "%,d", topRaw.toInt() * 100)} ft MSL"
                    else -> ""
                }
                "$cov bases ${String.format(Locale.US, "%,d", baseFt)} ft MSL$topPart"
            } else if (clean == "SKC" || clean == "CLR") {
                "Sky clear"
            } else {
                "Sky layer $clean (heights in hundreds of ft MSL)"
            }
        }
    }

    private fun expandTurbulence(value: String): String {
        val expanded = value
            .replace("MOD-SEV", "Moderate-to-severe")
            .replace("LGT-MOD", "Light-to-moderate")
            .replace(Regex("""\bNEG\b"""), "Negative (smooth)")
            .replace(Regex("""\bLGT\b"""), "Light")
            .replace(Regex("""\bMOD\b"""), "Moderate")
            .replace(Regex("""\bSEV\b"""), "Severe")
            .replace(Regex("""\bEXTRM\b"""), "Extreme")
            .replace(Regex("""\bCAT\b"""), "clear-air turbulence (CAT)")
            .replace(Regex("""\bCHOP\b"""), "chop (rhythmic bumpiness without altitude/attitude changes)")
            .replace(Regex("""\bOCNL\b"""), "occasional (1/3 or less of time)")
            .replace(Regex("""\bINTMT\b"""), "intermittent (1/3 to 2/3 of time)")
            .replace(Regex("""\bCONT\b"""), "continuous (> 2/3 of time)")
        return "Turbulence report: $expanded."
    }

    private fun expandIcing(value: String): String {
        val expanded = value
            .replace(Regex("""\bNEG\b"""), "Negative (none)")
            .replace(Regex("""\bTRACE\b"""), "Trace")
            .replace(Regex("""\bLGT-MOD\b"""), "Light-to-moderate")
            .replace(Regex("""\bMOD-SEV\b"""), "Moderate-to-severe")
            .replace(Regex("""\bLGT\b"""), "Light")
            .replace(Regex("""\bMOD\b"""), "Moderate")
            .replace(Regex("""\bSEV\b"""), "Severe")
            .replace(Regex("""\bRIME\b"""), "rime ice (milky/rough from small droplets)")
            .replace(Regex("""\bCLR\b"""), "clear ice (hard/glossy glaze from large supercooled drops)")
            .replace(Regex("""\bMXD\b"""), "mixed rime and clear ice")
        return "Icing report: $expanded."
    }
}

object WindsAloftParser {

    val STANDARD_ALTITUDES = listOf(3000, 6000, 9000, 12000, 18000, 24000, 30000, 34000, 39000)
    private val GROUP_REGEX = Regex("""^(\d{4})(?:([+-]\d{2})|(\d{2}))?$""")

    fun parse(rawInput: String): ParsedWindsAloft {
        val lines = rawInput.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) {
            return ParsedWindsAloft("", null, emptyList(), emptyList())
        }

        var altitudes = STANDARD_ALTITUDES
        var dataLine = lines.last()

        for (line in lines) {
            val tokens = line.split(Regex("""\s+"""))
            if (tokens.firstOrNull() == "FT" && tokens.drop(1).all { it.all(Char::isDigit) }) {
                altitudes = tokens.drop(1).map { it.toInt() }
            } else if (!line.startsWith("FD") && !line.startsWith("FB") && !line.startsWith("DATA") && !line.startsWith("VALID")) {
                dataLine = line
            }
        }

        val rowTokens = dataLine.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        // Special single-group helper: e.g., "FB 34000 731960"
        if (rowTokens.size == 3 && (rowTokens[0] == "FB" || rowTokens[0] == "FD") && rowTokens[1].all(Char::isDigit)) {
            val alt = rowTokens[1].toInt()
            val level = decodeGroup(rowTokens[2], alt)
            return ParsedWindsAloft(rawInput.trim(), null, listOf(level), listOf(level.token))
        }

        val hasStation = rowTokens.firstOrNull()?.let { it.length in 3..4 && it.first().isLetter() } == true
        val station = if (hasStation) rowTokens.first() else null
        val groups = if (hasStation) rowTokens.drop(1) else rowTokens

        val tokens = mutableListOf<DecodedToken>()
        if (station != null) {
            tokens += DecodedToken(
                id = "ALOFT:STATION",
                rawText = station,
                label = "Winds Aloft Station",
                plainMeaning = "Forecast winds (TRUE direction in knots) and temperatures (°C) aloft above $station.",
                pilotNote = "Winds Aloft directions are always TRUE north and altitudes are always feet MSL.",
            )
        }

        val omittedCount = (altitudes.size - groups.size).coerceAtLeast(0)
        val levels = mutableListOf<WindsAloftLevel>()

        for (altIdx in altitudes.indices) {
            val altFt = altitudes[altIdx]
            if (altIdx < omittedCount) {
                val omitToken = DecodedToken(
                    id = "ALOFT:OMITTED_ELEVATION",
                    rawText = "(${altFt} ft omitted)",
                    label = "${String.format(Locale.US, "%,d", altFt)} ft MSL (Omitted)",
                    plainMeaning = "No wind/temp forecast at ${String.format(Locale.US, "%,d", altFt)} ft MSL because this altitude is within 1,500 ft of station elevation.",
                    pilotNote = "FAA exam rule: Winds are omitted within 1,500 ft of station elevation; temperatures are omitted at 3,000 ft or within 2,500 ft of station elevation.",
                )
                levels += WindsAloftLevel(
                    altitudeFeetMsl = altFt,
                    rawGroup = "",
                    isLightAndVariable = false,
                    isOmittedForElevation = true,
                    directionTrueDeg = null,
                    speedKt = null,
                    temperatureC = null,
                    isTemperatureOmitted = true,
                    token = omitToken,
                )
                tokens += omitToken
            } else {
                val g = groups.getOrNull(altIdx - omittedCount) ?: break
                val decoded = decodeGroup(g, altFt)
                levels += decoded
                tokens += decoded.token
            }
        }

        return ParsedWindsAloft(
            rawText = rawInput.trim(),
            station = station,
            levels = levels,
            tokens = tokens,
        )
    }

    fun decodeGroup(rawGroup: String, altitudeFeetMsl: Int): WindsAloftLevel {
        val clean = rawGroup.trim()
        val match = GROUP_REGEX.matchEntire(clean)
        if (match == null) {
            val fallback = DecodedToken(
                id = "ALOFT:UNKNOWN",
                rawText = clean,
                label = "${String.format(Locale.US, "%,d", altitudeFeetMsl)} ft MSL",
                plainMeaning = "Unrecognized winds aloft group ($clean).",
            )
            return WindsAloftLevel(
                altitudeFeetMsl = altitudeFeetMsl,
                rawGroup = clean,
                isLightAndVariable = false,
                isOmittedForElevation = false,
                directionTrueDeg = null,
                speedKt = null,
                temperatureC = null,
                isTemperatureOmitted = true,
                token = fallback,
            )
        }

        val wind4 = match.groupValues[1]
        val signedTemp = match.groupValues[2]
        val unsignedTemp = match.groupValues[3]

        val steps = mutableListOf<String>()
        val isLightVar = wind4 == "9900"
        var dirDeg: Int? = null
        var spdKt: Int? = null
        var over199 = false
        var tokenId = "ALOFT:GROUP"

        if (isLightVar) {
            tokenId = "ALOFT:9900"
            steps += "9900 → Light and variable wind (< 5 knots)"
        } else {
            val dd = wind4.take(2).toInt()
            val ff = wind4.drop(2).toInt()
            if (dd in 51..86) {
                tokenId = "ALOFT:HIGH_WIND_51_86"
                dirDeg = (dd - 50) * 10
                spdKt = ff + 100
                over199 = ff == 99
                steps += "Direction '$dd' is 51–86 (wind ≥ 100 kt) → ($dd − 50) × 10 = ${String.format(Locale.US, "%03d", dirDeg)}° true"
                steps += if (over199) {
                    "Speed '$ff' + 100 → 199 knots or greater"
                } else {
                    "Speed '$ff' + 100 → $spdKt knots"
                }
            } else {
                dirDeg = dd * 10
                spdKt = ff
                steps += "Direction '$dd' × 10 = ${String.format(Locale.US, "%03d", dirDeg)}° true"
                steps += "Speed '$ff' = $spdKt knots"
            }
        }

        val tempOmitted = signedTemp.isEmpty() && unsignedTemp.isEmpty()
        val tempC: Int? = when {
            signedTemp.isNotEmpty() -> {
                val v = signedTemp.toInt()
                steps += "Temperature '$signedTemp' = $v°C"
                v
            }
            unsignedTemp.isNotEmpty() -> {
                val v = -unsignedTemp.toInt()
                steps += "Above 24,000 ft MSL minus sign is omitted → '$unsignedTemp' = $v°C"
                v
            }
            else -> {
                steps += "Temperature omitted (3,000 ft level or within 2,500 ft of station elevation)"
                null
            }
        }

        val altLabel = "${String.format(Locale.US, "%,d", altitudeFeetMsl)} ft MSL"
        val windDesc = when {
            isLightVar -> "Light and variable (< 5 kt)"
            over199 -> "${String.format(Locale.US, "%03d", dirDeg)}° true at ≥ 199 kt"
            else -> "${String.format(Locale.US, "%03d", dirDeg)}° true at $spdKt kt"
        }
        val tempDesc = tempC?.let { ", temperature $it°C" } ?: " (no temperature forecast at this level)"

        val token = DecodedToken(
            id = tokenId,
            rawText = clean,
            label = "Winds Aloft ($altLabel)",
            plainMeaning = "$altLabel: $windDesc$tempDesc.",
            mnemonic = if (tokenId == "ALOFT:HIGH_WIND_51_86") {
                "Directions 51–86 mean wind ≥ 100 kt: subtract 50 from direction tens, add 100 kt to speed."
            } else if (isLightVar) {
                "9900 always means light and variable wind (< 5 knots)."
            } else {
                null
            },
            mathSteps = steps,
            isAlert = (spdKt ?: 0) >= 100,
        )

        return WindsAloftLevel(
            altitudeFeetMsl = altitudeFeetMsl,
            rawGroup = clean,
            isLightAndVariable = isLightVar,
            isOmittedForElevation = false,
            directionTrueDeg = dirDeg,
            speedKt = spdKt,
            isOver199Kt = over199,
            temperatureC = tempC,
            isTemperatureOmitted = tempOmitted,
            token = token,
        )
    }
}

object AdvisoryParser {

    private val TEN_DIGIT_WINDOW_REGEX = Regex("""\b(\d{10})-(\d{10}|PERM)(?:EST)?\b""")
    private val NOTAM_BANG_REGEX = Regex("""^!([A-Z0-9]{3,4})\s+(\S+)""")

    val NOTAM_CONTRACTIONS: Map<String, Pair<String, Boolean>> = mapOf(
        "RWY" to ("Runway" to false),
        "TWY" to ("Taxiway" to false),
        "APRON" to ("Ramp / Apron surface" to false),
        "AD" to ("Aerodrome (entire airport)" to false),
        "OBST" to ("Obstruction (tower, crane, terrain)" to true),
        "NAV" to ("Navigation Aid (VOR, DME, ILS, GPS)" to false),
        "COM" to ("Communications frequency / outlet" to false),
        "SVC" to ("Airport Service (fuel, tower hours, customs)" to false),
        "ODP" to ("Obstacle Departure Procedure" to false),
        "SID" to ("Standard Instrument Departure" to false),
        "STAR" to ("Standard Terminal Arrival" to false),
        "IAP" to ("Instrument Approach Procedure" to false),
        "TFR" to ("Temporary Flight Restriction — check graphical boundaries before flight!" to true),
        "OTS" to ("Out of Service" to true),
        "U/S" to ("Unserviceable" to true),
        "CLSD" to ("Closed" to true),
        "PPR" to ("Prior Permission Required" to true),
        "LGTD" to ("Lighted" to false),
        "UNLGTD" to ("Unlighted — night collision hazard!" to true),
        "WIP" to ("Work in Progress (construction/mowing/crews)" to true),
        "FICON" to ("Field Condition report (runway surface contamination/braking)" to false),
    )

    fun parse(rawInput: String): ParsedAdvisory {
        val cleaned = rawInput.trim().replace(Regex("""\s+"""), " ")
        val upper = cleaned.uppercase(Locale.US)

        if (upper.contains("CONVECTIVE SIGMET")) {
            return parseHazardAdvisory(
                cleaned = cleaned,
                type = WeatherProductType.CONVECTIVE_SIGMET,
                subtype = "Convective SIGMET",
                criteria = "Issued for tornadoes, lines of thunderstorms, embedded thunderstorms, hail ≥ 3/4 inch, or surface gusts ≥ 50 kt. Valid up to 2 hours; implies severe turbulence, severe icing, and LLWS for ALL aircraft.",
                isUrgent = true,
            )
        }
        if (upper.contains("AIRMET SIERRA") || (upper.contains("AIRMET") && upper.contains("IFR"))) {
            return parseHazardAdvisory(
                cleaned = cleaned,
                type = WeatherProductType.AIRMET,
                subtype = "AIRMET SIERRA (IFR & Mountain Obscuration)",
                criteria = "AIRMET SIERRA covers ceilings < 1,000 ft and/or visibility < 3 SM affecting > 50% of an area, plus widespread mountain obscuration. Valid up to 6 hours.",
                isUrgent = false,
            )
        }
        if (upper.contains("AIRMET TANGO") || (upper.contains("AIRMET") && upper.contains("TURB"))) {
            return parseHazardAdvisory(
                cleaned = cleaned,
                type = WeatherProductType.AIRMET,
                subtype = "AIRMET TANGO (Turbulence, Strong Surface Winds ≥ 30 kt & LLWS)",
                criteria = "AIRMET TANGO covers moderate turbulence, sustained surface winds ≥ 30 kt, and non-convective low-level wind shear.",
                isUrgent = false,
            )
        }
        if (upper.contains("AIRMET ZULU") || (upper.contains("AIRMET") && upper.contains("ICE"))) {
            return parseHazardAdvisory(
                cleaned = cleaned,
                type = WeatherProductType.AIRMET,
                subtype = "AIRMET ZULU (Moderate Icing & Freezing Levels)",
                criteria = "AIRMET ZULU covers moderate airframe icing and provides freezing level altitude contours.",
                isUrgent = false,
            )
        }
        if (upper.contains("SIGMET")) {
            return parseHazardAdvisory(
                cleaned = cleaned,
                type = WeatherProductType.SIGMET,
                subtype = "Non-Convective SIGMET",
                criteria = "Issued for severe icing, severe or extreme turbulence / CAT, duststorms or sandstorms (< 3 SM), or volcanic ash. Valid up to 4 hours; hazardous to ALL aircraft.",
                isUrgent = true,
            )
        }

        return parseNotam(cleaned)
    }

    private fun parseNotam(cleaned: String): ParsedAdvisory {
        val tokens = mutableListOf<DecodedToken>()
        val bangMatch = NOTAM_BANG_REGEX.find(cleaned)
        val accountability = bangMatch?.groupValues?.get(1)
        val notamId = bangMatch?.groupValues?.get(2)

        val words = cleaned.split(" ")
        val affectedLocation = if (accountability == "FDC") {
            words.drop(2).firstOrNull { it.length in 3..4 && it.all(Char::isLetter) && it !in NOTAM_CONTRACTIONS }
        } else {
            words.drop(2).firstOrNull { it == accountability } ?: accountability
        }

        var validFrom: String? = null
        var validTo: String? = null
        val winMatch = TEN_DIGIT_WINDOW_REGEX.find(cleaned)
        if (winMatch != null) {
            validFrom = formatNotamTimestamp(winMatch.groupValues[1])
            validTo = if (winMatch.groupValues[2] == "PERM") "PERMANENT" else formatNotamTimestamp(winMatch.groupValues[2])
        }

        var urgent = false
        for (w in words) {
            if (w.startsWith("!") && accountability != null) {
                tokens += DecodedToken(
                    id = if (accountability == "FDC") "NOTAM:FDC" else "NOTAM:ACCOUNTABILITY",
                    rawText = w,
                    label = if (accountability == "FDC") "FDC Regulatory NOTAM" else "NOTAM Accountability",
                    plainMeaning = if (accountability == "FDC") {
                        "Flight Data Center NOTAM — regulatory changes to instrument procedures, charts, or TFR airspace."
                    } else {
                        "Local facility NOTAM accountable to $accountability."
                    },
                )
                continue
            }
            if (w == notamId) {
                tokens += DecodedToken(
                    id = "NOTAM:NUMBER",
                    rawText = w,
                    label = "NOTAM Number",
                    plainMeaning = "Sequential NOTAM identifier ($w) — MM/NNN denotes month and sequence number.",
                )
                continue
            }
            if (winMatch != null && w.contains(winMatch.value)) {
                tokens += DecodedToken(
                    id = "NOTAM:VALIDITY",
                    rawText = w,
                    label = "Effective Window (UTC)",
                    plainMeaning = "Effective from $validFrom until $validTo.",
                    mnemonic = "10-digit NOTAM timestamps use YYMMDDHHMM in UTC (Year, Month, Day, Hour, Minute).",
                )
                continue
            }

            val contraction = NOTAM_CONTRACTIONS[w]
            if (contraction != null) {
                if (contraction.second) urgent = true
                tokens += DecodedToken(
                    id = "NOTAM:$w",
                    rawText = w,
                    label = "NOTAM Keyword",
                    plainMeaning = contraction.first,
                    isAlert = contraction.second,
                )
                continue
            }

            tokens += DecodedToken(
                id = "NOTAM:TEXT",
                rawText = w,
                label = "NOTAM Detail",
                plainMeaning = "NOTAM text element: $w",
            )
        }

        val keywordsFound = words.mapNotNull { NOTAM_CONTRACTIONS[it]?.first }.distinct()
        val summary = buildString {
            append(if (accountability == "FDC") "FDC NOTAM" else "NOTAM")
            if (affectedLocation != null) append(" for $affectedLocation")
            if (keywordsFound.isNotEmpty()) append(": ${keywordsFound.joinToString(", ")}")
            if (validFrom != null && validTo != null) append(" ($validFrom to $validTo)")
        }

        return ParsedAdvisory(
            rawText = cleaned,
            productType = WeatherProductType.NOTAM,
            identifier = notamId,
            stationOrArea = affectedLocation,
            subtypeLabel = if (accountability == "FDC") "FDC NOTAM" else "Aerodrome / Facility NOTAM",
            validFromUtc = validFrom,
            validToUtc = validTo,
            plainSummary = summary,
            criteriaNote = "Always check both local aerodrome NOTAMs and FDC NOTAMs (TFRs and procedure amendments) prior to flight.",
            isUrgentHazard = urgent,
            tokens = tokens,
        )
    }

    private fun parseHazardAdvisory(
        cleaned: String,
        type: WeatherProductType,
        subtype: String,
        criteria: String,
        isUrgent: Boolean,
    ): ParsedAdvisory {
        val untilMatch = Regex("""VALID UNTIL (\d{4,6})Z?""").find(cleaned)
        val validUntil = untilMatch?.groupValues?.get(1)?.let {
            if (it.length == 6) "Day ${it.take(2)} ${it.substring(2, 4)}:${it.substring(4, 6)}Z" else "${it.take(2)}:${it.drop(2)}Z"
        }

        val words = cleaned.split(" ")
        val tokens = words.map { w ->
            val meaning = when (w) {
                "SIERRA" -> "AIRMET Sierra: IFR ceilings (< 1,000 ft) / visibility (< 3 SM) and mountain obscuration."
                "TANGO" -> "AIRMET Tango: Moderate turbulence, sustained surface winds ≥ 30 kt, and LLWS."
                "ZULU" -> "AIRMET Zulu: Moderate airframe icing and freezing levels."
                "CONVECTIVE" -> "Convective SIGMET: Severe/embedded/line thunderstorms — hazardous to all aircraft."
                "SIGMET" -> "Significant Meteorological Information — severe weather hazardous to all aircraft."
                "AIRMET" -> "Airmen's Meteorological Information — moderate hazards significant mainly to light/general aviation aircraft."
                "MTN", "OBSCN" -> "Mountain obscuration due to clouds, precipitation, smoke, or haze."
                "TURB" -> "Turbulence."
                "FRZLVL" -> "Freezing level (0°C altitude contour in hundreds of feet MSL)."
                "LLWS" -> "Low-level wind shear."
                "SEV" -> "Severe intensity."
                "MOD" -> "Moderate intensity."
                else -> "Advisory element: $w"
            }
            val alert = w in setOf("CONVECTIVE", "SIGMET", "SEV", "LLWS", "ICE", "OBSCN")
            DecodedToken(
                id = "ADV:$w",
                rawText = w,
                label = subtype,
                plainMeaning = meaning,
                pilotNote = if (w in setOf("SIERRA", "TANGO", "ZULU", "SIGMET", "CONVECTIVE")) criteria else null,
                isAlert = alert && isUrgent,
            )
        }

        return ParsedAdvisory(
            rawText = cleaned,
            productType = type,
            identifier = null,
            stationOrArea = null,
            subtypeLabel = subtype,
            validFromUtc = null,
            validToUtc = validUntil,
            plainSummary = "$subtype${validUntil?.let { " (valid until $it)" }.orEmpty()}",
            criteriaNote = criteria,
            isUrgentHazard = isUrgent,
            tokens = tokens,
        )
    }

    private fun formatNotamTimestamp(tenDigits: String): String {
        if (tenDigits.length != 10) return tenDigits
        val yy = tenDigits.substring(0, 2)
        val mm = tenDigits.substring(2, 4)
        val dd = tenDigits.substring(4, 6)
        val hh = tenDigits.substring(6, 8)
        val min = tenDigits.substring(8, 10)
        return "20$yy-$mm-$dd $hh:${min}Z"
    }
}

object UniversalWeatherDecoder {

    private val WINDS_ALOFT_GROUP_CHECK = Regex("""^(?:9900|\d{4}(?:[+-]\d{2}|\d{2})?)$""")

    fun decode(rawInput: String): DecodedWeatherReport {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return DecodedWeatherReport(
                rawText = "",
                productType = WeatherProductType.UNKNOWN,
                headline = "No report loaded",
                subheadline = "Paste any aviation weather report or select a station.",
                tokens = emptyList(),
            )
        }

        val upper = trimmed.uppercase(Locale.US)
        val firstLineTokens = upper.lines().first().trim().split(Regex("""\s+"""))
        val firstWord = firstLineTokens.firstOrNull().orEmpty()

        // 1. Convective SIGMET / AIRMET / SIGMET
        if (upper.contains("CONVECTIVE SIGMET") || upper.contains("AIRMET ") ||
            (upper.contains("SIGMET ") && !upper.startsWith("METAR") && !upper.startsWith("SPECI"))
        ) {
            val adv = AdvisoryParser.parse(upper)
            return DecodedWeatherReport(
                rawText = trimmed,
                productType = adv.productType,
                headline = adv.subtypeLabel,
                subheadline = adv.criteriaNote,
                tokens = adv.tokens,
                advisory = adv,
            )
        }

        // 2. NOTAM
        if (upper.startsWith("!") || Regex("""^[A-Z]\d{4}/\d{2}\b""").containsMatchIn(upper) || upper.contains("NOTAM")) {
            val adv = AdvisoryParser.parse(upper)
            return DecodedWeatherReport(
                rawText = trimmed,
                productType = WeatherProductType.NOTAM,
                headline = adv.plainSummary,
                subheadline = adv.criteriaNote,
                tokens = adv.tokens,
                advisory = adv,
            )
        }

        // 3. PIREP
        if ((upper.contains(" /OV ") || upper.startsWith("UA ") || upper.startsWith("UUA ") ||
                firstLineTokens.getOrNull(1) in setOf("UA", "UUA")) && upper.contains("/")
        ) {
            val pirep = PirepParser.parse(upper)
            val title = if (pirep.isUrgent) "Urgent PIREP (UUA)" else "Pilot Report (UA)"
            val sub = listOfNotNull(
                pirep.locationSummary,
                pirep.altitudeFeetMsl?.let { "${String.format(Locale.US, "%,d", it)} ft MSL" },
                pirep.aircraftType,
            ).joinToString(" · ").ifEmpty { "Pilot weather observation" }
            return DecodedWeatherReport(
                rawText = trimmed,
                productType = WeatherProductType.PIREP,
                headline = title,
                subheadline = sub,
                tokens = pirep.tokens,
                pirep = pirep,
            )
        }

        // 4. TAF
        if (firstWord == "TAF" || (upper.contains("FM") && Regex("""\b\d{4}/\d{4}\b""").containsMatchIn(upper))) {
            val taf = TafParser.parse(upper)
            return DecodedWeatherReport(
                rawText = trimmed,
                productType = WeatherProductType.TAF,
                headline = "TAF ${taf.station.orEmpty()}".trim(),
                subheadline = "${taf.periods.size} forecast period(s)",
                tokens = taf.tokens,
                taf = taf,
            )
        }

        // 5. Winds Aloft
        val looksLikeAloft = firstWord == "FT" || firstWord == "FB" || firstWord == "FD" ||
            (firstLineTokens.size >= 3 && firstLineTokens.drop(1).count { WINDS_ALOFT_GROUP_CHECK.matches(it) } >= 2)
        if (looksLikeAloft) {
            val aloft = WindsAloftParser.parse(upper)
            return DecodedWeatherReport(
                rawText = trimmed,
                productType = WeatherProductType.WINDS_ALOFT,
                headline = "Winds & Temps Aloft ${aloft.station.orEmpty()}".trim(),
                subheadline = "${aloft.levels.size} altitude level(s) (TRUE direction, knots, °C)",
                tokens = aloft.tokens,
                windsAloft = aloft,
            )
        }

        // 6. Default to METAR / SPECI
        val metar = MetarParser.parse(upper)
        return DecodedWeatherReport(
            rawText = trimmed,
            productType = metar.productType,
            headline = "${metar.productType.name} ${metar.station.orEmpty()}".trim(),
            subheadline = metar.flightCategory.triggerSummary,
            tokens = metar.tokens,
            metar = metar,
        )
    }
}
