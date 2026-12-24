package com.github.korurg.unit.feature.recommendation

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.recommendation.RecommendationSettingsService
import com.github.korurg.feature.recommendation.ui.RecommendationSettingsStateHolder
import com.github.korurg.feature.speedtest.SpeedTestService
import com.github.korurg.shared.serialization.AppJson
import com.github.korurg.shared.speed.DownloadSpeedMeter
import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.shared.speed.SpeedTestPresets
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RecommendationSettingsStateHolderTest {

    @Test
    fun `settings changes are saved and a measurement proposes a limit`() {
        val directory = Files.createTempDirectory("kmovie-recommendation-settings")
        try {
            val configuration = ConfigurationService(AppJson.file, directory.resolve("config.json"))
            var measuredUrl: String? = null
            val meter = mock<DownloadSpeedMeter> {
                on { measure(any(), any()) } doSuspendableAnswer { invocation ->
                    measuredUrl = invocation.getArgument(0)
                    SpeedResult.Measured(
                        bytesPerSecond = 12_500_000,
                        bytes = 10_000_000,
                        millis = 800,
                    )
                }
            }
            val speedTest = SpeedTestService(
                configuration = configuration,
                meter = meter,
                clientProvider = { mock<HttpClient>() },
            )
            val service = RecommendationSettingsService(
                configuration = configuration,
                speedTest = speedTest,
            )
            val holder = RecommendationSettingsStateHolder(service, CoroutineScope(testUnconfinedDispatcher()))

            assertEquals("70", holder.state.value.speedText)
            holder.updateSpeedText("120")
            assertEquals(120, configuration.appConfig.recommendationConfig.downloadSpeedMbps)

            holder.selectPreset("ovh")
            val ovhUrl = SpeedTestPresets.all.first { it.id == "ovh" }.url
            assertEquals(ovhUrl, configuration.appConfig.recommendationConfig.speedTestUrl)

            holder.measure()
            assertEquals(ovhUrl, measuredUrl)
            assertEquals(100, holder.state.value.proposedLimit)
            assertNotNull(holder.state.value.measured)

            holder.applyProposedLimit()
            assertEquals("100", holder.state.value.speedText)
            assertEquals(100, configuration.appConfig.recommendationConfig.downloadSpeedMbps)
            assertTrue(holder.state.value.limitApplied)

            holder.updatePreferredQuality(VideoQuality.P1080)
            assertEquals(VideoQuality.P1080, configuration.appConfig.recommendationConfig.preferredQuality)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}
