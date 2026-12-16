package com.geodar.zuluwx.core.parser.math

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
        if (runways.isEmpty()) return emptyList()
        if (windDirectionDeg == null || windSpeedKt <= 0) {
            return runways.map { rwy ->
                RunwayWindComponent(
                    runwayIdent = rwy.ident,
                    runwayHeadingDeg = rwy.magneticHeadingDeg,
                    headwindKt = 0.0,
                    crosswindKt = 0.0,
                    crosswindFromRight = false,
                    gustHeadwindKt = windGustKt?.let { 0.0 },
                    gustCrosswindKt = windGustKt?.let { 0.0 },
                )
            }
        }

        return runways.map { rwy ->
            // Signed angular difference in [-180, +180]: positive => wind from right of runway centerline
            val signedDelta = normalizeSignedDegrees(windDirectionDeg - rwy.magneticHeadingDeg)
            val rad = signedDelta * PI / 180.0
            val headwind = roundTenths(windSpeedKt * cos(rad))
            val crosswind = roundTenths(abs(windSpeedKt * sin(rad)))
            val gustHw = windGustKt?.let { roundTenths(it * cos(rad)) }
            val gustXw = windGustKt?.let { roundTenths(abs(it * sin(rad))) }

            RunwayWindComponent(
                runwayIdent = rwy.ident,
                runwayHeadingDeg = rwy.magneticHeadingDeg,
                headwindKt = headwind,
                crosswindKt = crosswind,
                crosswindFromRight = signedDelta > 0,
                gustHeadwindKt = gustHw,
                gustCrosswindKt = gustXw,
            )
        }.sortedWith(
            compareByDescending<RunwayWindComponent> { it.headwindKt }
                .thenBy { it.crosswindKt }
        )
    }

    fun pressureAltitudeFt(fieldElevationFt: Int, altimeterInHg: Double): Int {
        return (fieldElevationFt + (29.92 - altimeterInHg) * 1000.0).roundToInt()
    }

    fun isaTemperatureC(pressureAltitudeFt: Int): Double {
        return roundHundredths(15.0 - 1.98 * (pressureAltitudeFt / 1000.0))
    }

    fun densityAltitudeFt(
        fieldElevationFt: Int,
        altimeterInHg: Double,
        oatCelsius: Double,
    ): Int {
        val pa = fieldElevationFt + (29.92 - altimeterInHg) * 1000.0
        val isa = 15.0 - 1.98 * (pa / 1000.0)
        return (pa + 118.8 * (oatCelsius - isa)).roundToInt()
    }

    fun estimatedCloudBaseAglFt(temperatureC: Double, dewpointC: Double): Int {
        val spread = (temperatureC - dewpointC).coerceAtLeast(0.0)
        return ((spread / 2.5) * 1000.0).roundToInt()
    }

    private fun normalizeSignedDegrees(rawDiff: Int): Int {
        var d = rawDiff % 360
        if (d > 180) d -= 360
        if (d <= -180) d += 360
        return d
    }

    private fun roundTenths(value: Double): Double =
        (value * 10.0).roundToInt() / 10.0

    private fun roundHundredths(value: Double): Double =
        (value * 100.0).roundToInt() / 100.0
}
