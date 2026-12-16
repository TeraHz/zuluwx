package com.geodar.zuluwx.core.parser.math

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class CockpitMathTest {

    private val kjfkRunways = listOf(
        RunwayEnd("04L", 44, 12079),
        RunwayEnd("22R", 224, 12079),
        RunwayEnd("13L", 134, 10000),
        RunwayEnd("31R", 314, 10000),
    )

    @Test
    fun `resolves headwind, crosswind, right_left side, gusts, and sorts favored runway first`() {
        // Wind 300 at 20G30 -> Runway 31R (314 deg) has 14 deg left crosswind (wind from left of 314)
        val components = CockpitMath.resolveRunwayWinds(
            runways = kjfkRunways,
            windDirectionDeg = 300,
            windSpeedKt = 20,
            windGustKt = 30,
        )

        assertThat(components.first().runwayIdent).isEqualTo("31R")
        assertThat(components.first().headwindKt).isWithin(0.2).of(19.4)
        assertThat(components.first().crosswindKt).isWithin(0.2).of(4.8)
        assertThat(components.first().crosswindFromRight).isFalse()
        assertThat(components.first().gustCrosswindKt).isWithin(0.2).of(7.3)
    }

    @Test
    fun `calculates pressure altitude, ISA temperature, density altitude, and AGL cloud base`() {
        // Elevation 1,000 ft, Altimeter 29.42 inHg -> PA = 1,000 + (29.92 - 29.42)*1000 = 1,500 ft
        val pa = CockpitMath.pressureAltitudeFt(fieldElevationFt = 1000, altimeterInHg = 29.42)
        assertThat(pa).isEqualTo(1500)

        // ISA at 1,500 ft = 15 - (1.98 * 1.5) = 12.03 C
        val isa = CockpitMath.isaTemperatureC(1500)
        assertThat(isa).isWithin(0.1).of(12.03)

        // At OAT 27C (~15C above ISA), DA = 1,500 + 120 * (27 - 12.03) = ~3,296 ft
        val da = CockpitMath.densityAltitudeFt(fieldElevationFt = 1000, altimeterInHg = 29.42, oatCelsius = 27.0)
        assertThat(da).isIn(3250..3350)

        // Spread (22 - 12) = 10C -> (10 / 2.5) * 1,000 = 4,000 ft AGL
        val cloudBase = CockpitMath.estimatedCloudBaseAglFt(temperatureC = 22.0, dewpointC = 12.0)
        assertThat(cloudBase).isEqualTo(4000)
    }
}
