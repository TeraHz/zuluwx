package com.geodar.zuluwx.core.data.model

import com.geodar.zuluwx.core.parser.math.RunwayEnd
import com.geodar.zuluwx.core.parser.model.WeatherProductType
import com.geodar.zuluwx.core.parser.study.MasteryCardState
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("White"),
    DARK("Dark"),
    OLED("OLED Black"),
}

@Serializable
enum class TextScalePreset(val label: String, val scaleFactor: Float) {
    COMPACT("Compact", 0.90f),
    DEFAULT("Standard", 1.00f),
    LARGE("Large", 1.15f),
    EXTRA_LARGE("Extra Large", 1.30f),
}

@Serializable
data class UserSettings(
    val homeStationIcao: String = DEFAULT_HOME_ICAO,
    val favoriteStations: List<String> = DEFAULT_FAVORITES,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val textScale: TextScalePreset = TextScalePreset.DEFAULT,
    val useZuluTime: Boolean = true,
    val widgetRefreshMinutes: Int = 30,
) {
    companion object {
        const val DEFAULT_HOME_ICAO = "KJFK"
        val DEFAULT_FAVORITES = listOf("KJFK", "KORD", "KDEN", "KLAX")
    }
}

@Serializable
data class AirportInfo(
    val icao: String,
    val name: String,
    val city: String,
    val region: String,
    val elevationFt: Int,
    val timeZoneId: String,
    val runways: List<RunwayEnd>,
)

@Serializable
enum class NotableWeatherCategory(val title: String) {
    THUNDERSTORMS("Thunderstorms & Squalls"),
    ICING_WINTER("Freezing & Winter Precip"),
    LOW_IFR_FOG("Low IFR & Obscuration"),
    STRONG_WINDS("Strong Winds & Gusts"),
    RICH_REMARKS("Notable Remarks"),
}

@Serializable
data class NotableWeatherSpot(
    val stationIcao: String,
    val category: NotableWeatherCategory,
    val highlightBadge: String,
    val rawReport: String,
    val productType: WeatherProductType = WeatherProductType.METAR,
)

@Serializable
data class StationBriefing(
    val stationIcao: String,
    val airport: AirportInfo,
    val rawMetar: String?,
    val rawTaf: String?,
    val metarFetchedAtEpochMs: Long?,
    val tafFetchedAtEpochMs: Long?,
    val isOfflineFallback: Boolean,
)

@Serializable
data class PortableBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val settings: UserSettings,
    val mastery: List<MasteryCardState>,
)
