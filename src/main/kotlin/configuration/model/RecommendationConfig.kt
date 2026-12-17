package com.github.korurg.configuration.model

import com.github.korurg.shared.video.VideoQuality
import kotlinx.serialization.Serializable

/**
 * How a release is picked for watching.
 *
 * [downloadSpeedMbps] is the connection budget a release has to fit into: the app
 * compares a release's bitrate with it. [speedTestUrl] is the file a speed measurement
 * downloads; presets can replace it, and a custom address is kept for networks where the
 * default is blocked or slow. [preferredQuality] picks the quality target instead of the
 * monitor resolution; `null` means any quality.
 */
@Serializable
data class RecommendationConfig(
    val downloadSpeedMbps: Int = DEFAULT_DOWNLOAD_SPEED_MBPS,
    val speedTestUrl: String = DEFAULT_SPEED_TEST_URL,
    val preferredQuality: VideoQuality? = null,
) {
    companion object {
        /** Default download speed mbps. */
        const val DEFAULT_DOWNLOAD_SPEED_MBPS = 70

        /** Min download speed mbps. */
        const val MIN_DOWNLOAD_SPEED_MBPS = 1

        /** Max download speed mbps. */
        const val MAX_DOWNLOAD_SPEED_MBPS = 10_000

        /** Default speed test URL. */
        const val DEFAULT_SPEED_TEST_URL = "https://speed.cloudflare.com/__down?bytes=50000000"
    }
}
