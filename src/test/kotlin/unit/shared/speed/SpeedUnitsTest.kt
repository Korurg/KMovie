package com.github.korurg.unit.shared.speed

import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.shared.speed.SpeedUnits
import com.github.korurg.shared.speed.formatMegabitsPerSecond
import com.github.korurg.shared.speed.formatSpeedSampleMegabytes
import com.github.korurg.shared.speed.formatSpeedSampleSeconds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpeedUnitsTest {

    @Test
    fun `bytes per second are converted to decimal megabits per second`() {
        assertEquals(8.0, SpeedUnits.megabitsPerSecond(1_000_000))
        assertEquals(70.0, SpeedUnits.megabitsPerSecond(8_750_000))
        assertEquals(70.0, SpeedResult.Measured(8_750_000, 8_750_000, 1_000).megabitsPerSecond)
    }

    @Test
    fun `a release bitrate uses the same decimal megabits`() {
        val bitrate = SpeedUnits.bitrateMegabitsPerSecond(sizeBytes = 1_000_000_000, seconds = 100)

        assertEquals(80.0, bitrate)
        assertNull(SpeedUnits.bitrateMegabitsPerSecond(sizeBytes = 0, seconds = 100))
        assertNull(SpeedUnits.bitrateMegabitsPerSecond(sizeBytes = 100, seconds = 0))
    }

    @Test
    fun `speed and data sample formatting use decimal units`() {
        assertEquals("70.0", formatMegabitsPerSecond(70.0))
        assertEquals("62.5", formatSpeedSampleMegabytes(62_500_000))
        assertTrue(formatSpeedSampleSeconds(1_500) == "1.5")
    }
}
