package com.github.korurg.unit.feature.speedtest

import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.shared.speed.speedLimitFromMeasurement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SpeedLimitRulesTest {

    @Test
    fun `a measured speed becomes a rounded limit`() {
        val result = SpeedResult.Measured(bytesPerSecond = 12_345_678, bytes = 1, millis = 1)

        assertEquals(99, speedLimitFromMeasurement(result))
    }

    @Test
    fun `a tiny measurement is clamped to the minimum limit`() {
        val result = SpeedResult.Measured(bytesPerSecond = 1, bytes = 1, millis = 1)

        assertEquals(1, speedLimitFromMeasurement(result))
    }

    @Test
    fun `a huge measurement is clamped to the maximum limit`() {
        val result = SpeedResult.Measured(bytesPerSecond = 2_000_000_000, bytes = 1, millis = 1)

        assertEquals(10_000, speedLimitFromMeasurement(result))
    }

    @Test
    fun `a failed measurement proposes no limit`() {
        assertNull(speedLimitFromMeasurement(SpeedResult.Failed("timeout")))
    }

    @Test
    fun `seventy megabits per second stays seventy after the round trip`() {
        val measured = SpeedResult.Measured(bytesPerSecond = 8_750_000, bytes = 1, millis = 1)

        assertEquals(70, speedLimitFromMeasurement(measured))
    }
}
