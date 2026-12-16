package com.geodar.zuluwx.core.parser

import com.geodar.zuluwx.core.parser.model.DecodedToken
import com.geodar.zuluwx.core.parser.model.MetarSlot
import com.geodar.zuluwx.core.parser.model.WeatherPhenomenon

internal object WeatherLexicon {

    data class PhenomenonDef(
        val code: String,
        val name: String,
        val mnemonic: String? = null,
        val pilotNote: String? = null,
        val isHazard: Boolean = false,
    )

    val DESCRIPTORS: Map<String, PhenomenonDef> = mapOf(
        "MI" to PhenomenonDef("MI", "Shallow", mnemonic = "MI = MInor depth (< 6 ft AGL, e.g., MIFG shallow ground fog)"),
        "PR" to PhenomenonDef("PR", "Partial", mnemonic = "PR = PaRtial coverage of the aerodrome"),
        "BC" to PhenomenonDef("BC", "Patches", mnemonic = "BC = Patches (French 'Bancs') scattered across the airport"),
        "DR" to PhenomenonDef("DR", "Low Drifting", mnemonic = "DR = Low DRifting (< 6 ft AGL, blown by wind)"),
        "BL" to PhenomenonDef("BL", "Blowing", mnemonic = "BL = BLowing (lifted 6 ft or higher, reducing visibility)"),
        "SH" to PhenomenonDef("SH", "Showers", pilotNote = "Showery precipitation indicates convective instability (cumuliform clouds)."),
        "TS" to PhenomenonDef(
            "TS",
            "Thunderstorm",
            pilotNote = "Thunder heard or lightning detected at the station; expect wind shear, turbulence, and hail/icing hazards.",
            isHazard = true,
        ),
        "FZ" to PhenomenonDef(
            "FZ",
            "Freezing",
            pilotNote = "Supercooled droplets freeze on impact with sub-zero airframes or surfaces — structural icing hazard.",
            isHazard = true,
        ),
    )

    val PHENOMENA: Map<String, PhenomenonDef> = mapOf(
        "DZ" to PhenomenonDef("DZ", "Drizzle"),
        "RA" to PhenomenonDef("RA", "Rain"),
        "SN" to PhenomenonDef("SN", "Snow"),
        "SG" to PhenomenonDef("SG", "Snow Grains", mnemonic = "SG = Snow Grains (tiny flat/elongated ice grains from stratus)"),
        "IC" to PhenomenonDef("IC", "Ice Crystals", mnemonic = "IC = Ice Crystals (diamond dust suspended in very cold air)"),
        "PL" to PhenomenonDef(
            "PL",
            "Ice Pellets",
            mnemonic = "PL = Ice PeLlets",
            pilotNote = "Ice pellets at the surface indicate warmer air aloft (temperature inversion) where freezing rain likely exists.",
            isHazard = true,
        ),
        "GR" to PhenomenonDef(
            "GR",
            "Hail",
            mnemonic = "GR = 'GRavel' — Hailstones 1/4 inch (5 mm) or larger (French 'Grele')",
            pilotNote = "Indicates strong thunderstorm updrafts capable of airframe damage.",
            isHazard = true,
        ),
        "GS" to PhenomenonDef(
            "GS",
            "Small Hail / Snow Pellets",
            mnemonic = "GS = Small Hail (< 1/4 inch, French 'Gresil')",
            isHazard = true,
        ),
        "UP" to PhenomenonDef(
            "UP",
            "Unknown Precipitation",
            pilotNote = "Reported only by automated stations when the precipitation sensor cannot classify the type.",
        ),
        "BR" to PhenomenonDef(
            "BR",
            "Mist",
            mnemonic = "BR = 'Baby Rain' — Mist reducing visibility to 5/8 SM through 6 SM (vs. FG Fog < 5/8 SM)",
            pilotNote = "FAA exam rule: BR is reported when visibility is 5/8 to 6 SM; below 5/8 SM it becomes FG (Fog).",
        ),
        "FG" to PhenomenonDef(
            "FG",
            "Fog",
            mnemonic = "FG = Fog (visibility strictly less than 5/8 SM unless qualified by MI, PR, BC, or VC)",
            isHazard = true,
        ),
        "FU" to PhenomenonDef(
            "FU",
            "Smoke",
            mnemonic = "FU = Fume — Smoke (French 'Fumee')",
        ),
        "VA" to PhenomenonDef(
            "VA",
            "Volcanic Ash",
            pilotNote = "Never fly through volcanic ash — severe abrasive and turbine/piston engine failure hazard.",
            isHazard = true,
        ),
        "DU" to PhenomenonDef("DU", "Widespread Dust"),
        "SA" to PhenomenonDef("SA", "Sand"),
        "HZ" to PhenomenonDef("HZ", "Haze", pilotNote = "Dry particles suspended in stable air; degrades air-to-ground slant visibility into the sun."),
        "PY" to PhenomenonDef("PY", "Spray", mnemonic = "PY = sPraY blown from water surfaces"),
        "PO" to PhenomenonDef("PO", "Dust / Sand Whirls", mnemonic = "PO = Dust whirls (French 'Poussiere')"),
        "SQ" to PhenomenonDef(
            "SQ",
            "Squalls",
            pilotNote = "Sudden wind speed jump of at least 16 kt to 22 kt or more lasting at least 1 minute.",
            isHazard = true,
        ),
        "FC" to PhenomenonDef(
            "FC",
            "Funnel Cloud / Tornado",
            mnemonic = "FC = Funnel Cloud (+FC = Tornado or Waterspout touching down)",
            isHazard = true,
        ),
        "SS" to PhenomenonDef("SS", "Sandstorm", isHazard = true),
        "DS" to PhenomenonDef("DS", "Duststorm", isHazard = true),
    )

    val PRESSURE_TENDENCY_CODES: Map<Int, String> = mapOf(
        0 to "Increasing, then decreasing",
        1 to "Increasing, then steady (or increasing more slowly)",
        2 to "Increasing steadily or unsteadily",
        3 to "Decreasing or steady, then increasing",
        4 to "Steady (net pressure unchanged)",
        5 to "Decreasing, then increasing",
        6 to "Decreasing, then steady (or decreasing more slowly)",
        7 to "Decreasing steadily or unsteadily",
        8 to "Steady or increasing, then decreasing",
    )

    fun parseWeatherToken(raw: String, slot: MetarSlot? = MetarSlot.WEATHER): Pair<WeatherPhenomenon, DecodedToken>? {
        if (raw.isBlank()) return null
        var cursor = raw
        var intensity: String? = null
        var intensityLabel: String? = null

        when {
            cursor.startsWith("-") -> {
                intensity = "-"
                intensityLabel = "Light"
                cursor = cursor.removePrefix("-")
            }
            cursor.startsWith("+") -> {
                intensity = "+"
                intensityLabel = "Heavy"
                cursor = cursor.removePrefix("+")
            }
            cursor.startsWith("VC") -> {
                intensity = "VC"
                intensityLabel = "In the Vicinity (5–10 SM)"
                cursor = cursor.removePrefix("VC")
            }
        }

        if (cursor.isEmpty() || cursor.length % 2 != 0) return null

        val descriptors = mutableListOf<PhenomenonDef>()
        val phenomena = mutableListOf<PhenomenonDef>()

        var idx = 0
        while (idx < cursor.length) {
            val pair = cursor.substring(idx, idx + 2)
            val desc = DESCRIPTORS[pair]
            val phen = PHENOMENA[pair]
            when {
                desc != null && phenomena.isEmpty() -> descriptors += desc
                phen != null -> phenomena += phen
                else -> return null
            }
            idx += 2
        }

        if (descriptors.isEmpty() && phenomena.isEmpty()) return null
        // A bare descriptor without phenomenon is only valid for TS (thunderstorm without precip)
        if (phenomena.isEmpty() && descriptors.any { it.code != "TS" }) return null

        // Special case: +FC means Tornado or Waterspout
        val isTornado = intensity == "+" && phenomena.any { it.code == "FC" }

        val parts = buildList {
            if (isTornado) {
                add("Tornado or Waterspout")
            } else {
                if (intensityLabel != null && intensity != "VC") add(intensityLabel)
                descriptors.forEach { add(it.name) }
                phenomena.forEach { add(it.name) }
                if (intensity == "VC") add("in the vicinity (5–10 SM from airport)")
            }
        }
        val summary = parts.joinToString(" ")
        val mnemonics = (descriptors.mapNotNull { it.mnemonic } + phenomena.mapNotNull { it.mnemonic })
            .distinct()
            .takeIf { it.isNotEmpty() }
            ?.joinToString(" · ")
        val notes = buildList {
            if (intensity == "VC") {
                add("VC (Vicinity) means 5 to 10 SM from the airport reference point, not on the field.")
            }
            descriptors.mapNotNullTo(this) { it.pilotNote }
            phenomena.mapNotNullTo(this) { it.pilotNote }
        }.distinct().takeIf { it.isNotEmpty() }?.joinToString(" ")

        val isHazard = isTornado || descriptors.any { it.isHazard } || phenomena.any { it.isHazard }
        val primaryCode = phenomena.firstOrNull()?.code ?: descriptors.first().code

        val model = WeatherPhenomenon(
            raw = raw,
            intensityOrProximity = intensity,
            descriptors = descriptors.map { it.code },
            phenomena = phenomena.map { it.code },
            summary = summary,
        )
        val token = DecodedToken(
            id = "WX:$primaryCode",
            rawText = raw,
            label = "Present Weather",
            plainMeaning = summary,
            slot = slot,
            mnemonic = mnemonics,
            pilotNote = notes,
            isAlert = isHazard,
        )
        return model to token
    }
}
