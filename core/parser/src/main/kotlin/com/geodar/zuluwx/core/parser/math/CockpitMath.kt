package com.geodar.zuluwx.core.parser.math

import kotlinx.serialization.Serializable

@Serializable
data class RunwayEnd(
    val ident: String,
    val magneticHeadingDeg: Int,
    val lengthFt: Int = 0,
)

@Serializable
data class RunwayWindComponent(
    val runwayIdent: String,
    val runwayHeadingDeg: Int,
    val headwindKt: Double,
    val crosswindKt: Double,
    val crosswindFromRight: Boolean,
    val gustHeadwindKt: Double? = null,
    val gustCrosswindKt: Double? = null,
)

object CockpitMath {
    fun resolveRunwayWinds(
        runways: List<RunwayEnd>,
        windDirectionDeg: Int?,
        windSpeedKt: Int,
        windGustKt: Int? = null,
    ): List<RunwayWindComponent> {
        throw UnsupportedOperationException("resolveRunwayWinds not yet implemented")
    }

    fun pressureAltitudeFt(fieldElevationFt: Int, altimeterInHg: Double): Int {
        throw UnsupportedOperationException("pressureAltitudeFt not yet implemented")
    }

    fun isaTemperatureC(pressureAltitudeFt: Int): Double {
        throw UnsupportedOperationException("isaTemperatureC not yet implemented")
    }

    fun densityAltitudeFt(
        fieldElevationFt: Int,
        altimeterInHg: Double,
        oatCelsius: Double,
    ): Int {
        throw UnsupportedOperationException("densityAltitudeFt not yet implemented")
    }

    fun estimatedCloudBaseAglFt(temperatureC: Double, dewpointC: Double): Int {
        throw UnsupportedOperationException("estimatedCloudBaseAglFt not yet implemented")
    }
}
