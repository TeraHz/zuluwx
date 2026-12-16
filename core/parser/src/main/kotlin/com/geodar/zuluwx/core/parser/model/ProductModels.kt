package com.geodar.zuluwx.core.parser.model

import kotlinx.serialization.Serializable

@Serializable
enum class TafChangeType(val label: String, val ruleSummary: String) {
    INITIAL(
        label = "Initial Forecast",
        ruleSummary = "Baseline conditions at the start of the TAF valid window.",
    ),
    FM(
        label = "From (FM)",
        ruleSummary = "Rapid and complete change (usually < 1 hour); ALL prior forecast conditions are superseded.",
    ),
    BECMG(
        label = "Becoming (BECMG)",
        ruleSummary = "Gradual permanent change across the ddhh/ddhh window; unmentioned elements carry forward from prior group.",
    ),
    TEMPO(
        label = "Temporary (TEMPO)",
        ruleSummary = "Temporary fluctuations lasting less than 1 hour at a time and less than half of the stated window.",
    ),
    PROB30(
        label = "30% Probability",
        ruleSummary = "30% chance of the described conditions (often thunderstorms or precipitation) within the window.",
    ),
    PROB40(
        label = "40% Probability",
        ruleSummary = "40% chance of the described conditions within the window.",
    ),
}

@Serializable
data class LowLevelWindShear(
    val raw: String,
    val heightFeetAgl: Int,
    val directionTrueDeg: Int,
    val speedKt: Int,
)

@Serializable
data class TafPeriod(
    val changeType: TafChangeType,
    val rawHeader: String,
    val rawText: String,
    val startDay: Int?,
    val startHourUtc: Int?,
    val startMinuteUtc: Int = 0,
    val endDay: Int?,
    val endHourUtc: Int?,
    val wind: WindInfo? = null,
    val visibility: VisibilityInfo? = null,
    val isNsw: Boolean = false,
    val weather: List<WeatherPhenomenon> = emptyList(),
    val skyLayers: List<SkyLayer> = emptyList(),
    val windShear: LowLevelWindShear? = null,
    val effectiveFlightCategory: FlightCategory = FlightCategory.UNKNOWN,
    val tokens: List<DecodedToken> = emptyList(),
)

@Serializable
data class ParsedTaf(
    val rawText: String,
    val station: String?,
    val isAmended: Boolean,
    val isCorrected: Boolean,
    val issueDay: Int?,
    val issueHourUtc: Int?,
    val issueMinuteUtc: Int?,
    val validFromDay: Int?,
    val validFromHourUtc: Int?,
    val validToDay: Int?,
    val validToHourUtc: Int?,
    val periods: List<TafPeriod>,
    val tokens: List<DecodedToken>,
)

@Serializable
data class ParsedPirep(
    val rawText: String,
    val isUrgent: Boolean,
    val stationContext: String?,
    val locationRaw: String?,
    val locationSummary: String?,
    val timeUtcRaw: String?,
    val altitudeRaw: String?,
    val altitudeFeetMsl: Int?,
    val aircraftType: String?,
    val skySummary: String?,
    val weatherSummary: String?,
    val temperatureC: Int?,
    val windSummary: String?,
    val turbulenceSummary: String?,
    val icingSummary: String?,
    val remarksSummary: String?,
    val tokens: List<DecodedToken>,
)

@Serializable
data class WindsAloftLevel(
    val altitudeFeetMsl: Int,
    val rawGroup: String,
    val isLightAndVariable: Boolean,
    val isOmittedForElevation: Boolean,
    val directionTrueDeg: Int?,
    val speedKt: Int?,
    val isOver199Kt: Boolean = false,
    val temperatureC: Int?,
    val isTemperatureOmitted: Boolean = false,
    val token: DecodedToken,
)

@Serializable
data class ParsedWindsAloft(
    val rawText: String,
    val station: String?,
    val levels: List<WindsAloftLevel>,
    val tokens: List<DecodedToken>,
)

@Serializable
data class ParsedAdvisory(
    val rawText: String,
    val productType: WeatherProductType,
    val identifier: String?,
    val stationOrArea: String?,
    val subtypeLabel: String,
    val validFromUtc: String?,
    val validToUtc: String?,
    val plainSummary: String,
    val criteriaNote: String,
    val isUrgentHazard: Boolean,
    val tokens: List<DecodedToken>,
)

@Serializable
data class DecodedWeatherReport(
    val rawText: String,
    val productType: WeatherProductType,
    val headline: String,
    val subheadline: String,
    val tokens: List<DecodedToken>,
    val metar: ParsedMetar? = null,
    val taf: ParsedTaf? = null,
    val pirep: ParsedPirep? = null,
    val windsAloft: ParsedWindsAloft? = null,
    val advisory: ParsedAdvisory? = null,
)
