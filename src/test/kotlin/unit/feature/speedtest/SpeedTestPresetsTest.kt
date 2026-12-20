package com.github.korurg.unit.feature.speedtest

import com.github.korurg.configuration.model.RecommendationConfig
import com.github.korurg.shared.speed.SpeedTestPresets
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SpeedTestPresetsTest {

    @Test
    fun `the default preset is the default configured target`() {
        assertEquals(RecommendationConfig.DEFAULT_SPEED_TEST_URL, SpeedTestPresets.default.url)
        assertEquals(SpeedTestPresets.default, SpeedTestPresets.presetFor(RecommendationConfig.DEFAULT_SPEED_TEST_URL))
    }

    @Test
    fun `presets have unique ids and absolute urls`() {
        assertEquals(SpeedTestPresets.all.size, SpeedTestPresets.all.map { it.id }.toSet().size)
        assertEquals(SpeedTestPresets.all.size, SpeedTestPresets.all.map { it.url }.toSet().size)
        SpeedTestPresets.all.forEach { preset ->
            assertNotNull(SpeedTestPresets.presetFor(preset.url)?.takeIf { it.id == preset.id })
            assertTrue(
                preset.url.startsWith("http://") || preset.url.startsWith("https://"),
                "not an absolute URL: ${preset.url}",
            )
        }
    }
}
