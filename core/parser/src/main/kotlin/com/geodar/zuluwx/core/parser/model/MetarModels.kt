package com.geodar.zuluwx.core.parser.model

import kotlinx.serialization.Serializable

@Serializable
enum class WeatherProductType {
    METAR,
    SPECI,
    TAF,
    PIREP,
    WINDS_ALOFT,
    NOTAM,
    AIRMET,
    SIGMET,
    CONVECTIVE_SIGMET,
    UNKNOWN,
}

@Serializable
enum class FlightCategory {
    VFR,
    MVFR,
    IFR,
    LIFR,
    UNKNOWN,
}

@Serializable
enum class MetarSlot(val order: Int, val title: String, val defaultOmittedReason: String) {
    REPORT_TYPE(
        order = 1,
        title = "Report Type",
        defaultOmittedReason = "Omitted when a feed strips the leading METAR prefix; routine hourly observation is implied.",
    ),
    STATION_ICAO(
        order = 2,
        title = "Station ICAO",
        defaultOmittedReason = "Required 4-character ICAO station identifier.",
    ),
    DAY_TIME_ZULU(
        order = 3,
        title = "Day & Time (Z)",
        defaultOmittedReason = "Required 6-digit UTC day, hour, and minute timestamp ending in Z.",
    ),
    MODIFIER(
        order = 4,
        title = "Modifier",
        defaultOmittedReason = "Omitted when a routine report is observer-reviewed and uncorrected (neither AUTO nor COR).",
    ),
    WIND(
        order = 5,
        title = "Surface Wind",
        defaultOmittedReason = "Omitted only if wind sensors are completely unavailable at observation time.",
    ),
    VARIABLE_WIND(
        order = 6,
        title = "Variable Wind",
        defaultOmittedReason = "Omitted unless wind direction fluctuates by 60° or more AND wind speed exceeds 6 knots.",
    ),
    VISIBILITY(
        order = 7,
        title = "Prevailing Visibility",
        defaultOmittedReason = "Omitted only when visibility sensors are offline or replaced by CAVOK in international reports.",
    ),
    RVR(
        order = 8,
        title = "Runway Visual Range",
        defaultOmittedReason = "Omitted when visibility exceeds 1 SM (and RVR exceeds 6,000 ft) or the airport lacks RVR sensors.",
    ),
    WEATHER(
        order = 9,
        title = "Present Weather",
        defaultOmittedReason = "Omitted when no precipitation, obscuration, or convective weather is occurring at the station.",
    ),
    SKY_CONDITION(
        order = 10,
        title = "Sky Condition",
        defaultOmittedReason = "Omitted only when replaced by CAVOK (no clouds below 5,000 ft and no CB/TCU) or missing sensor data.",
    ),
    TEMP_DEWPOINT(
        order = 11,
        title = "Temp / Dewpoint",
        defaultOmittedReason = "Omitted only when temperature/dewpoint sensors are inoperative.",
    ),
    ALTIMETER(
        order = 12,
        title = "Altimeter",
        defaultOmittedReason = "Omitted only when barometric pressure sensors are inoperative.",
    ),
    REMARKS(
        order = 13,
        title = "Remarks (RMK)",
        defaultOmittedReason = "Omitted in many non-US reports or when no supplemental sensor/observer remarks apply.",
    ),
}

@Serializable
data class DecodedToken(
    val id: String,
    val rawText: String,
    val label: String,
    val plainMeaning: String,
    val slot: MetarSlot? = null,
    val mnemonic: String? = null,
    val mathSteps: List<String> = emptyList(),
    val pilotNote: String? = null,
    val isAlert: Boolean = false,
)

@Serializable
data class MetarSlotStatus(
    val slot: MetarSlot,
    val isPresent: Boolean,
    val rawValues: List<String>,
    val explanation: String,
)

@Serializable
data class FlightCategoryAssessment(
    val category: FlightCategory,
    val ceilingFeetAgl: Int?,
    val visibilityStatuteMiles: Double?,
    val ceilingCategory: FlightCategory?,
    val visibilityCategory: FlightCategory?,
    val triggerSummary: String,
    val examNote: String? = null,
)

@Serializable
data class WindInfo(
    val raw: String,
    val isCalm: Boolean,
    val isVariable: Boolean,
    val directionTrueDeg: Int?,
    val speedKt: Int,
    val gustKt: Int? = null,
    val originalUnit: String = "KT",
    val originalSpeed: Int = speedKt,
    val originalGust: Int? = gustKt,
)

@Serializable
data class VariableWindRange(
    val raw: String,
    val fromTrueDeg: Int,
    val toTrueDeg: Int,
)

@Serializable
data class VisibilityInfo(
    val raw: String,
    val statuteMiles: Double,
    val isLessThan: Boolean = false,
    val isGreaterThan: Boolean = false,
    val meters: Int? = null,
    val isCavok: Boolean = false,
)

@Serializable
data class RvrInfo(
    val raw: String,
    val runwayIdent: String,
    val minFeet: Int,
    val maxFeet: Int? = null,
    val minPrefix: String? = null,
    val maxPrefix: String? = null,
    val trend: String? = null,
)

@Serializable
enum class SkyCoverage {
    SKC,
    CLR,
    NSC,
    NCD,
    FEW,
    SCT,
    BKN,
    OVC,
    VV,
    CAVOK,
    ;

    val isCeiling: Boolean
        get() = this == BKN || this == OVC || this == VV
}

@Serializable
data class SkyLayer(
    val raw: String,
    val coverage: SkyCoverage,
    val altitudeFeetAgl: Int?,
    val convectiveType: String? = null,
)

@Serializable
data class WeatherPhenomenon(
    val raw: String,
    val intensityOrProximity: String? = null,
    val descriptors: List<String> = emptyList(),
    val phenomena: List<String> = emptyList(),
    val summary: String,
)

@Serializable
data class ParsedMetar(
    val rawText: String,
    val productType: WeatherProductType,
    val station: String?,
    val dayOfMonth: Int?,
    val hourUtc: Int?,
    val minuteUtc: Int?,
    val modifiers: List<String>,
    val wind: WindInfo?,
    val variableWind: VariableWindRange?,
    val visibility: VisibilityInfo?,
    val rvrs: List<RvrInfo>,
    val weather: List<WeatherPhenomenon>,
    val skyLayers: List<SkyLayer>,
    val temperatureC: Int?,
    val dewpointC: Int?,
    val exactTemperatureC: Double?,
    val exactDewpointC: Double?,
    val altimeterInHg: Double?,
    val altimeterHpa: Int?,
    val seaLevelPressureHpa: Double?,
    val stationAutomationType: String?,
    val maintenanceNeeded: Boolean,
    val flightCategory: FlightCategoryAssessment,
    val tokens: List<DecodedToken>,
    val remarkTokens: List<DecodedToken>,
    val slotStrip: List<MetarSlotStatus>,
    val unrecognizedTokens: List<String> = emptyList(),
)
