package com.github.korurg.shared.video

import kotlinx.serialization.Serializable

/**
 * Video quality of a release, ordered from the lowest to the highest.
 *
 * Jackett reports it as text, ffprobe as a resolution, TorrServer not at all; all of
 * them convert to this enum, so sorting and filtering compare a value instead of a
 * string. [label] is what the UI shows and what is stored in the release row.
 */
@Serializable
enum class VideoQuality(val label: String) {
    P720("720p"),
    P1080("1080p"),
    P1440("1440p"),
    P2160("2160p"),
    UNKNOWN("unknown"),
}
