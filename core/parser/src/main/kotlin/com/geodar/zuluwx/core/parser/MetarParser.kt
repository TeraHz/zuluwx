package com.geodar.zuluwx.core.parser

import com.geodar.zuluwx.core.parser.model.FlightCategory
import com.geodar.zuluwx.core.parser.model.FlightCategoryAssessment
import com.geodar.zuluwx.core.parser.model.ParsedMetar
import com.geodar.zuluwx.core.parser.model.SkyLayer

object MetarParser {
    fun parse(rawInput: String): ParsedMetar {
        throw UnsupportedOperationException("MetarParser.parse not yet implemented")
    }

    fun assessFlightCategory(
        visibilitySm: Double?,
        skyLayers: List<SkyLayer>,
    ): FlightCategoryAssessment {
        return FlightCategoryAssessment(
            category = FlightCategory.UNKNOWN,
            ceilingFeetAgl = null,
            visibilityStatuteMiles = visibilitySm,
            ceilingCategory = null,
            visibilityCategory = null,
            triggerSummary = "Unimplemented",
        )
    }
}
