package com.geodar.zuluwx.core.parser

import com.geodar.zuluwx.core.parser.model.DecodedWeatherReport
import com.geodar.zuluwx.core.parser.model.ParsedAdvisory
import com.geodar.zuluwx.core.parser.model.ParsedPirep
import com.geodar.zuluwx.core.parser.model.ParsedTaf
import com.geodar.zuluwx.core.parser.model.ParsedWindsAloft
import java.time.Instant
import java.time.ZoneId

object TafParser {
    fun parse(rawInput: String): ParsedTaf {
        throw UnsupportedOperationException("TafParser.parse not yet implemented")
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
        throw UnsupportedOperationException("TafParser.formatWindowLabel not yet implemented")
    }
}

object PirepParser {
    fun parse(rawInput: String): ParsedPirep {
        throw UnsupportedOperationException("PirepParser.parse not yet implemented")
    }
}

object WindsAloftParser {
    fun parse(rawInput: String): ParsedWindsAloft {
        throw UnsupportedOperationException("WindsAloftParser.parse not yet implemented")
    }

    fun decodeGroup(rawGroup: String, altitudeFeetMsl: Int): com.geodar.zuluwx.core.parser.model.WindsAloftLevel {
        throw UnsupportedOperationException("WindsAloftParser.decodeGroup not yet implemented")
    }
}

object AdvisoryParser {
    fun parse(rawInput: String): ParsedAdvisory {
        throw UnsupportedOperationException("AdvisoryParser.parse not yet implemented")
    }
}

object UniversalWeatherDecoder {
    fun decode(rawInput: String): DecodedWeatherReport {
        throw UnsupportedOperationException("UniversalWeatherDecoder.decode not yet implemented")
    }
}
