package com.github.korurg.unit.feature.jackett

import com.github.korurg.feature.jackett.api.native.NativeInfo
import com.github.korurg.feature.jackett.api.native.NativeProbeStream
import com.github.korurg.feature.jackett.api.native.NativeRelease
import com.github.korurg.feature.jackett.mapper.qualityFromText
import com.github.korurg.feature.jackett.mapper.toSearchResult
import com.github.korurg.shared.video.VideoQuality
import kotlin.test.Test
import kotlin.test.assertEquals

class NativeQualityTest {

    private fun probe(width: Int, height: Int): NativeProbeStream = NativeProbeStream(
        codecName = "h264",
        codecType = "video",
        width = width,
        height = height,
    )

    @Test
    fun `2k and 1440p are recognised as 1440p`() {
        assertEquals(VideoQuality.P1440, qualityFromText("Show.S01.2K.WEB-DL"))
        assertEquals(VideoQuality.P1440, qualityFromText("Movie 1440p BDRip"))
        assertEquals(VideoQuality.P1080, qualityFromText("Movie 1080p BDRip"))
        assertEquals(VideoQuality.P2160, qualityFromText("Movie 2160p BDRip"))
    }

    @Test
    fun `a 1440p probe stream is mapped to 1440p`() {
        val release = NativeRelease(
            title = "Movie",
            ffprobe = listOf(probe(2560, 1440)),
        )

        assertEquals(VideoQuality.P1440, release.toSearchResult().quality)
    }

    @Test
    fun `a 1440 quality field is mapped to 1440p`() {
        val release = NativeRelease(
            title = "Movie",
            info = NativeInfo(quality = 1440),
        )

        assertEquals(VideoQuality.P1440, release.toSearchResult().quality)
    }
}
