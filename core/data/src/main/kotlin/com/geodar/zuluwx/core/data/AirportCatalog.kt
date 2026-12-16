package com.geodar.zuluwx.core.data

import com.geodar.zuluwx.core.data.model.AirportInfo
import com.geodar.zuluwx.core.parser.math.RunwayEnd
import java.util.Locale

object AirportCatalog {

    private fun rwyPair(
        endA: String,
        hdgA: Int,
        endB: String,
        hdgB: Int,
        lengthFt: Int,
    ): List<RunwayEnd> = listOf(
        RunwayEnd(endA, hdgA, lengthFt),
        RunwayEnd(endB, hdgB, lengthFt),
    )

    val ALL: List<AirportInfo> = listOf(
        AirportInfo(
            icao = "KJFK",
            name = "John F. Kennedy International",
            city = "New York",
            region = "NY",
            elevationFt = 13,
            timeZoneId = "America/New_York",
            runways = rwyPair("04L", 44, "22R", 224, 12079) +
                rwyPair("04R", 44, "22L", 224, 8400) +
                rwyPair("13L", 134, "31R", 314, 10000) +
                rwyPair("13R", 134, "31L", 314, 14511),
        ),
        AirportInfo(
            icao = "KORD",
            name = "Chicago O'Hare International",
            city = "Chicago",
            region = "IL",
            elevationFt = 680,
            timeZoneId = "America/Chicago",
            runways = rwyPair("09L", 90, "27R", 270, 7500) +
                rwyPair("10L", 90, "28R", 270, 13000) +
                rwyPair("10C", 90, "28C", 270, 10800) +
                rwyPair("04R", 42, "22L", 222, 8075),
        ),
        AirportInfo(
            icao = "KDEN",
            name = "Denver International",
            city = "Denver",
            region = "CO",
            elevationFt = 5434,
            timeZoneId = "America/Denver",
            runways = rwyPair("16R", 170, "34L", 350, 16000) +
                rwyPair("16L", 170, "34R", 350, 12000) +
                rwyPair("08", 80, "26", 260, 12000) +
                rwyPair("07", 80, "25", 260, 12000),
        ),
        AirportInfo(
            icao = "KLAX",
            name = "Los Angeles International",
            city = "Los Angeles",
            region = "CA",
            elevationFt = 128,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("06L", 69, "24R", 249, 8926) +
                rwyPair("06R", 69, "24L", 249, 10885) +
                rwyPair("07L", 69, "25R", 249, 12923) +
                rwyPair("07R", 69, "25L", 249, 11095),
        ),
        AirportInfo(
            icao = "KATL",
            name = "Hartsfield-Jackson Atlanta International",
            city = "Atlanta",
            region = "GA",
            elevationFt = 1026,
            timeZoneId = "America/New_York",
            runways = rwyPair("08L", 94, "26R", 274, 9000) +
                rwyPair("09L", 94, "27R", 274, 12390) +
                rwyPair("10", 94, "28", 274, 9000),
        ),
        AirportInfo(
            icao = "KBOS",
            name = "Boston Logan International",
            city = "Boston",
            region = "MA",
            elevationFt = 20,
            timeZoneId = "America/New_York",
            runways = rwyPair("04R", 35, "22L", 215, 10006) +
                rwyPair("09", 92, "27", 272, 7001) +
                rwyPair("15R", 149, "33L", 329, 10083),
        ),
        AirportInfo(
            icao = "KDFW",
            name = "Dallas/Fort Worth International",
            city = "Dallas-Fort Worth",
            region = "TX",
            elevationFt = 607,
            timeZoneId = "America/Chicago",
            runways = rwyPair("17C", 176, "35C", 356, 13401) +
                rwyPair("18L", 176, "36R", 356, 13400) +
                rwyPair("13R", 134, "31L", 314, 9301),
        ),
        AirportInfo(
            icao = "KSFO",
            name = "San Francisco International",
            city = "San Francisco",
            region = "CA",
            elevationFt = 13,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("28L", 284, "10R", 104, 11381) +
                rwyPair("28R", 284, "10L", 104, 11870) +
                rwyPair("01L", 14, "19R", 194, 7650) +
                rwyPair("01R", 14, "19L", 194, 8650),
        ),
        AirportInfo(
            icao = "KSEA",
            name = "Seattle-Tacoma International",
            city = "Seattle",
            region = "WA",
            elevationFt = 432,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("16L", 164, "34R", 344, 11901) +
                rwyPair("16C", 164, "34C", 344, 9426) +
                rwyPair("16R", 164, "34L", 344, 8500),
        ),
        AirportInfo(
            icao = "KMIA",
            name = "Miami International",
            city = "Miami",
            region = "FL",
            elevationFt = 9,
            timeZoneId = "America/New_York",
            runways = rwyPair("08R", 92, "26L", 272, 10506) +
                rwyPair("09", 92, "27", 272, 13016) +
                rwyPair("12", 125, "30", 305, 9355),
        ),
        AirportInfo(
            icao = "KLGA",
            name = "LaGuardia",
            city = "New York",
            region = "NY",
            elevationFt = 21,
            timeZoneId = "America/New_York",
            runways = rwyPair("04", 44, "22", 224, 7001) + rwyPair("13", 134, "31", 314, 7003),
        ),
        AirportInfo(
            icao = "KEWR",
            name = "Newark Liberty International",
            city = "Newark",
            region = "NJ",
            elevationFt = 18,
            timeZoneId = "America/New_York",
            runways = rwyPair("04L", 39, "22R", 219, 11000) +
                rwyPair("04R", 39, "22L", 219, 10000) +
                rwyPair("11", 108, "29", 288, 6726),
        ),
        AirportInfo(
            icao = "KTEB",
            name = "Teterboro",
            city = "Teterboro",
            region = "NJ",
            elevationFt = 9,
            timeZoneId = "America/New_York",
            runways = rwyPair("06", 60, "24", 240, 6013) + rwyPair("01", 12, "19", 192, 7000),
        ),
        AirportInfo(
            icao = "KHPN",
            name = "Westchester County",
            city = "White Plains",
            region = "NY",
            elevationFt = 439,
            timeZoneId = "America/New_York",
            runways = rwyPair("16", 162, "34", 342, 6549) + rwyPair("11", 111, "29", 291, 4451),
        ),
        AirportInfo(
            icao = "KDXR",
            name = "Danbury Municipal",
            city = "Danbury",
            region = "CT",
            elevationFt = 457,
            timeZoneId = "America/New_York",
            runways = rwyPair("08", 82, "26", 262, 4422) + rwyPair("17", 172, "35", 352, 3135),
        ),
        AirportInfo(
            icao = "KOXC",
            name = "Waterbury-Oxford",
            city = "Oxford",
            region = "CT",
            elevationFt = 726,
            timeZoneId = "America/New_York",
            runways = rwyPair("18", 181, "36", 1, 5800),
        ),
        AirportInfo(
            icao = "KPOU",
            name = "Hudson Valley Regional",
            city = "Poughkeepsie",
            region = "NY",
            elevationFt = 165,
            timeZoneId = "America/New_York",
            runways = rwyPair("06", 64, "24", 244, 5001) + rwyPair("15", 152, "33", 332, 3003),
        ),
        AirportInfo(
            icao = "KBDR",
            name = "Igor I. Sikorsky Memorial",
            city = "Bridgeport",
            region = "CT",
            elevationFt = 9,
            timeZoneId = "America/New_York",
            runways = rwyPair("06", 60, "24", 240, 4677) + rwyPair("11", 112, "29", 292, 4761),
        ),
        AirportInfo(
            icao = "KBDL",
            name = "Bradley International",
            city = "Windsor Locks",
            region = "CT",
            elevationFt = 173,
            timeZoneId = "America/New_York",
            runways = rwyPair("06", 60, "24", 240, 9510) + rwyPair("15", 149, "33", 329, 6847),
        ),
        AirportInfo(
            icao = "KPHL",
            name = "Philadelphia International",
            city = "Philadelphia",
            region = "PA",
            elevationFt = 36,
            timeZoneId = "America/New_York",
            runways = rwyPair("09R", 95, "27L", 275, 12000) + rwyPair("17", 170, "35", 350, 6500),
        ),
        AirportInfo(
            icao = "KDCA",
            name = "Ronald Reagan Washington National",
            city = "Washington",
            region = "DC",
            elevationFt = 15,
            timeZoneId = "America/New_York",
            runways = rwyPair("01", 6, "19", 186, 7169) + rwyPair("15", 153, "33", 333, 5204),
        ),
        AirportInfo(
            icao = "KIAD",
            name = "Washington Dulles International",
            city = "Dulles",
            region = "VA",
            elevationFt = 312,
            timeZoneId = "America/New_York",
            runways = rwyPair("01C", 11, "19C", 191, 11500) + rwyPair("12", 121, "30", 301, 10501),
        ),
        AirportInfo(
            icao = "KBWI",
            name = "Baltimore/Washington International",
            city = "Baltimore",
            region = "MD",
            elevationFt = 146,
            timeZoneId = "America/New_York",
            runways = rwyPair("10", 105, "28", 285, 10503) + rwyPair("15R", 155, "33L", 335, 9501),
        ),
        AirportInfo(
            icao = "KCLT",
            name = "Charlotte Douglas International",
            city = "Charlotte",
            region = "NC",
            elevationFt = 748,
            timeZoneId = "America/New_York",
            runways = rwyPair("18C", 183, "36C", 3, 10000) + rwyPair("05", 55, "23", 235, 7502),
        ),
        AirportInfo(
            icao = "KMCO",
            name = "Orlando International",
            city = "Orlando",
            region = "FL",
            elevationFt = 96,
            timeZoneId = "America/New_York",
            runways = rwyPair("18L", 184, "36R", 4, 12005) + rwyPair("17R", 184, "35L", 4, 10000),
        ),
        AirportInfo(
            icao = "KTPA",
            name = "Tampa International",
            city = "Tampa",
            region = "FL",
            elevationFt = 26,
            timeZoneId = "America/New_York",
            runways = rwyPair("01L", 7, "19R", 187, 11002) + rwyPair("10", 97, "28", 277, 6999),
        ),
        AirportInfo(
            icao = "KEYW",
            name = "Key West International",
            city = "Key West",
            region = "FL",
            elevationFt = 3,
            timeZoneId = "America/New_York",
            runways = rwyPair("09", 92, "27", 272, 5076),
        ),
        AirportInfo(
            icao = "KMDW",
            name = "Chicago Midway International",
            city = "Chicago",
            region = "IL",
            elevationFt = 620,
            timeZoneId = "America/Chicago",
            runways = rwyPair("13C", 135, "31C", 315, 6522) + rwyPair("04R", 44, "22L", 224, 6445),
        ),
        AirportInfo(
            icao = "KDTW",
            name = "Detroit Metropolitan Wayne County",
            city = "Detroit",
            region = "MI",
            elevationFt = 645,
            timeZoneId = "America/Detroit",
            runways = rwyPair("04L", 36, "22R", 216, 12003) + rwyPair("09L", 94, "27R", 274, 8708),
        ),
        AirportInfo(
            icao = "KMSP",
            name = "Minneapolis-St Paul International",
            city = "Minneapolis",
            region = "MN",
            elevationFt = 842,
            timeZoneId = "America/Chicago",
            runways = rwyPair("12L", 120, "30R", 300, 8200) + rwyPair("04", 44, "22", 224, 11006),
        ),
        AirportInfo(
            icao = "KCLE",
            name = "Cleveland Hopkins International",
            city = "Cleveland",
            region = "OH",
            elevationFt = 791,
            timeZoneId = "America/New_York",
            runways = rwyPair("06R", 60, "24L", 240, 9953) + rwyPair("10", 103, "28", 283, 6018),
        ),
        AirportInfo(
            icao = "KBUF",
            name = "Buffalo Niagara International",
            city = "Buffalo",
            region = "NY",
            elevationFt = 728,
            timeZoneId = "America/New_York",
            runways = rwyPair("05", 54, "23", 234, 8829) + rwyPair("14", 142, "32", 322, 5374),
        ),
        AirportInfo(
            icao = "KMEM",
            name = "Memphis International",
            city = "Memphis",
            region = "TN",
            elevationFt = 341,
            timeZoneId = "America/Chicago",
            runways = rwyPair("18C", 181, "36C", 1, 11120) + rwyPair("09", 90, "27", 270, 8946),
        ),
        AirportInfo(
            icao = "KBNA",
            name = "Nashville International",
            city = "Nashville",
            region = "TN",
            elevationFt = 599,
            timeZoneId = "America/Chicago",
            runways = rwyPair("02L", 21, "20R", 201, 7704) + rwyPair("13", 134, "31", 314, 11030),
        ),
        AirportInfo(
            icao = "KIAH",
            name = "George Bush Intercontinental",
            city = "Houston",
            region = "TX",
            elevationFt = 97,
            timeZoneId = "America/Chicago",
            runways = rwyPair("08L", 87, "26R", 267, 9000) + rwyPair("15L", 150, "33R", 330, 12001),
        ),
        AirportInfo(
            icao = "KAUS",
            name = "Austin-Bergstrom International",
            city = "Austin",
            region = "TX",
            elevationFt = 542,
            timeZoneId = "America/Chicago",
            runways = rwyPair("18R", 175, "36L", 355, 12250) + rwyPair("18L", 175, "36R", 355, 9000),
        ),
        AirportInfo(
            icao = "KICT",
            name = "Wichita Dwight D. Eisenhower National",
            city = "Wichita",
            region = "KS",
            elevationFt = 1333,
            timeZoneId = "America/Chicago",
            runways = rwyPair("01L", 14, "19R", 194, 10301) + rwyPair("14", 141, "32", 321, 6301),
        ),
        AirportInfo(
            icao = "KAPA",
            name = "Centennial",
            city = "Englewood / Denver",
            region = "CO",
            elevationFt = 5885,
            timeZoneId = "America/Denver",
            runways = rwyPair("17L", 170, "35R", 350, 10001) + rwyPair("10", 101, "28", 281, 4800),
        ),
        AirportInfo(
            icao = "KBJC",
            name = "Rocky Mountain Metropolitan",
            city = "Broomfield",
            region = "CO",
            elevationFt = 5673,
            timeZoneId = "America/Denver",
            runways = rwyPair("12L", 115, "30R", 295, 9000) + rwyPair("03", 30, "21", 210, 3600),
        ),
        AirportInfo(
            icao = "KASE",
            name = "Aspen-Pitkin County",
            city = "Aspen",
            region = "CO",
            elevationFt = 7820,
            timeZoneId = "America/Denver",
            runways = rwyPair("15", 151, "33", 331, 8006),
        ),
        AirportInfo(
            icao = "KSLC",
            name = "Salt Lake City International",
            city = "Salt Lake City",
            region = "UT",
            elevationFt = 4230,
            timeZoneId = "America/Denver",
            runways = rwyPair("16L", 164, "34R", 344, 12002) + rwyPair("14", 140, "32", 320, 4892),
        ),
        AirportInfo(
            icao = "KABQ",
            name = "Albuquerque International Sunport",
            city = "Albuquerque",
            region = "NM",
            elevationFt = 5355,
            timeZoneId = "America/Denver",
            runways = rwyPair("08", 80, "26", 260, 13793) + rwyPair("03", 33, "21", 213, 10000),
        ),
        AirportInfo(
            icao = "KPHX",
            name = "Phoenix Sky Harbor International",
            city = "Phoenix",
            region = "AZ",
            elevationFt = 1135,
            timeZoneId = "America/Phoenix",
            runways = rwyPair("08", 78, "26", 258, 11489) + rwyPair("07L", 78, "25R", 258, 10300),
        ),
        AirportInfo(
            icao = "KLAS",
            name = "Harry Reid International",
            city = "Las Vegas",
            region = "NV",
            elevationFt = 2181,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("08L", 79, "26R", 259, 14515) + rwyPair("01R", 14, "19L", 194, 9771),
        ),
        AirportInfo(
            icao = "KSAN",
            name = "San Diego International",
            city = "San Diego",
            region = "CA",
            elevationFt = 17,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("09", 95, "27", 275, 9400),
        ),
        AirportInfo(
            icao = "KSNA",
            name = "John Wayne / Orange County",
            city = "Santa Ana",
            region = "CA",
            elevationFt = 56,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("20R", 195, "02L", 15, 5700),
        ),
        AirportInfo(
            icao = "KVNY",
            name = "Van Nuys",
            city = "Van Nuys",
            region = "CA",
            elevationFt = 802,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("16R", 163, "34L", 343, 8001),
        ),
        AirportInfo(
            icao = "KOAK",
            name = "Oakland San Francisco Bay",
            city = "Oakland",
            region = "CA",
            elevationFt = 9,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("30", 296, "12", 116, 10520) + rwyPair("28R", 280, "10L", 100, 5458),
        ),
        AirportInfo(
            icao = "KSJC",
            name = "San Jose Mineta International",
            city = "San Jose",
            region = "CA",
            elevationFt = 62,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("30L", 305, "12R", 125, 11000),
        ),
        AirportInfo(
            icao = "KPAO",
            name = "Palo Alto",
            city = "Palo Alto",
            region = "CA",
            elevationFt = 7,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("31", 311, "13", 131, 2443),
        ),
        AirportInfo(
            icao = "KSQL",
            name = "San Carlos",
            city = "San Carlos",
            region = "CA",
            elevationFt = 5,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("30", 302, "12", 122, 2621),
        ),
        AirportInfo(
            icao = "KPDX",
            name = "Portland International",
            city = "Portland",
            region = "OR",
            elevationFt = 31,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("10R", 103, "28L", 283, 11000) + rwyPair("03", 31, "21", 211, 6000),
        ),
        AirportInfo(
            icao = "KBFI",
            name = "Boeing Field / King County",
            city = "Seattle",
            region = "WA",
            elevationFt = 21,
            timeZoneId = "America/Los_Angeles",
            runways = rwyPair("14R", 136, "32L", 316, 10007),
        ),
        AirportInfo(
            icao = "PANC",
            name = "Ted Stevens Anchorage International",
            city = "Anchorage",
            region = "AK",
            elevationFt = 151,
            timeZoneId = "America/Anchorage",
            runways = rwyPair("07R", 71, "25L", 251, 12400) + rwyPair("15", 147, "33", 327, 10865),
        ),
        AirportInfo(
            icao = "PAFA",
            name = "Fairbanks International",
            city = "Fairbanks",
            region = "AK",
            elevationFt = 439,
            timeZoneId = "America/Anchorage",
            runways = rwyPair("02L", 23, "20R", 203, 11800),
        ),
        AirportInfo(
            icao = "PHNL",
            name = "Daniel K. Inouye International",
            city = "Honolulu",
            region = "HI",
            elevationFt = 13,
            timeZoneId = "Pacific/Honolulu",
            runways = rwyPair("08L", 80, "26R", 260, 12312) + rwyPair("04R", 42, "22L", 222, 9000),
        ),
        AirportInfo(
            icao = "EGLL",
            name = "London Heathrow",
            city = "London",
            region = "UK",
            elevationFt = 83,
            timeZoneId = "Europe/London",
            runways = rwyPair("09L", 90, "27R", 270, 12802) + rwyPair("09R", 90, "27L", 270, 12008),
        ),
        AirportInfo(
            icao = "LFPG",
            name = "Paris Charles de Gaulle",
            city = "Paris",
            region = "FR",
            elevationFt = 392,
            timeZoneId = "Europe/Paris",
            runways = rwyPair("08L", 86, "26R", 266, 13829) + rwyPair("09R", 86, "27L", 266, 13780),
        ),
        AirportInfo(
            icao = "RJTT",
            name = "Tokyo Haneda International",
            city = "Tokyo",
            region = "JP",
            elevationFt = 35,
            timeZoneId = "Asia/Tokyo",
            runways = rwyPair("16L", 157, "34R", 337, 11024) + rwyPair("04", 42, "22", 222, 8202),
        ),
        AirportInfo(
            icao = "CYYZ",
            name = "Toronto Pearson International",
            city = "Toronto",
            region = "ON",
            elevationFt = 569,
            timeZoneId = "America/Toronto",
            runways = rwyPair("05", 57, "23", 237, 11120) + rwyPair("15L", 147, "33R", 327, 11050),
        ),
    )

    private val BY_ICAO: Map<String, AirportInfo> = ALL.associateBy { it.icao }

    fun lookup(icao: String): AirportInfo {
        val norm = normalizeIcao(icao)
        return BY_ICAO[norm] ?: AirportInfo(
            icao = norm,
            name = "$norm Weather Station",
            city = "Custom ICAO Station",
            region = "",
            elevationFt = 0,
            timeZoneId = "UTC",
            runways = emptyList(),
        )
    }

    fun search(query: String, limit: Int = 20): List<AirportInfo> {
        val q = query.trim()
        if (q.isEmpty()) return ALL.take(limit)
        val upper = q.uppercase(Locale.US)
        val lower = q.lowercase(Locale.US)

        val matches = ALL.sortedWith(
            compareBy<AirportInfo> { info ->
                val iataCandidate = info.icao.removePrefix("K")
                when {
                    info.icao == upper -> 0
                    iataCandidate == upper -> 1
                    info.icao.startsWith(upper) -> 2
                    info.city.lowercase(Locale.US).startsWith(lower) -> 3
                    info.name.lowercase(Locale.US).contains(lower) || info.city.lowercase(Locale.US).contains(lower) -> 4
                    else -> 99
                }
            }.thenBy { it.icao }
        ).filter { info ->
            val iata = info.icao.removePrefix("K")
            info.icao.contains(upper) ||
                iata == upper ||
                info.name.lowercase(Locale.US).contains(lower) ||
                info.city.lowercase(Locale.US).contains(lower) ||
                info.region.lowercase(Locale.US) == lower
        }

        if (matches.isNotEmpty()) return matches.take(limit)

        // Allow adding any valid 4-character ICAO directly from search
        if (upper.length == 4 && upper.all { it.isLetterOrDigit() }) {
            return listOf(lookup(upper))
        }
        return emptyList()
    }

    fun normalizeIcao(raw: String): String {
        val u = raw.trim().uppercase(Locale.US)
        return if (u.length == 3 && u.all(Char::isLetter)) "K$u" else u
    }
}
