package com.github.korurg.feature.jackett

import com.github.korurg.feature.jackett.api.native.NativeInfo
import com.github.korurg.feature.jackett.api.native.NativeProbeStream
import com.github.korurg.feature.jackett.api.native.NativeRelease
import com.github.korurg.feature.jackett.domain.MediaTrack
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.shared.video.VideoQuality

/**
 * Maps Jackett's native search hit to the app's [SearchResult].
 *
 * Everything the wire format leaves implicit is resolved here once: quality from the
 * release name, the ffprobe streams or the tracker's own field; media tracks from the
 * probe; durations from the `hh:mm:ss` tags. The client stays a transport.
 */
internal fun NativeRelease.toSearchResult(): SearchResult {
    val streams = ffprobe.orEmpty()
    val videoStreams = streams.filter { it.codecType.equals("video", true) && !it.codecName.equals("mjpeg", true) }
    val audioStreams = streams.filter { it.codecType.equals("audio", true) }
    val durations = videoStreams.mapNotNull { it.tags?.duration?.let(::parseDurationSeconds) }
    val average = durations.takeIf { it.isNotEmpty() }?.average()?.toLong()
    val quality = qualityFromText(title)
        ?: qualityFromProbe(videoStreams)
        ?: qualityFromInfo(info)
        ?: VideoQuality.UNKNOWN
    return SearchResult(
        title = title,
        size = size?.takeIf { it > 0 },
        quality = quality,
        categories = category.orEmpty().map { it.toString() }.ifEmpty { listOfNotNull(categoryDesc) },
        audio = info?.voices.orEmpty().filter { it.isNotBlank() }
            .ifEmpty { languages.orEmpty().filter { it.isNotBlank() } },
        seasons = info?.seasons.orEmpty().filter { it > 0 }.distinct().sorted(),
        seeders = seeders?.takeIf { it >= 0 }?.toLong(),
        peers = peers?.takeIf { it >= 0 }?.toLong(),
        episodeCount = durations.size,
        avgEpisodeSeconds = average,
        totalSeconds = durations.sum().takeIf { it > 0 },
        link = link?.takeIf { it.isNotBlank() },
        magnetUri = magnetUri?.takeIf { it.isNotBlank() },
        tracker = tracker?.takeIf { it.isNotBlank() },
        publishDate = publishDate?.takeIf { it.isNotBlank() },
        sizeName = info?.sizeName?.takeIf { it.isNotBlank() },
        originalName = info?.originalname?.takeIf { it.isNotBlank() },
        releaseYear = info?.relased?.takeIf { it > 1900 },
        videoCodec = videoStreams.firstOrNull()?.codecName,
        resolution = videoStreams.firstOrNull()?.let { stream ->
            val width = stream.width
            val height = stream.height
            if (width != null && height != null) "$width×$height" else null
        },
        videoTracks = videoStreams.map { it.toMediaTrack(quality.label.takeIf { quality != VideoQuality.UNKNOWN }) },
        audioTracks = audioStreams.map { it.toMediaTrack(null) },
    )
}

private fun NativeProbeStream.toMediaTrack(fallbackTitle: String?): MediaTrack = MediaTrack(
    kind = codecType.orEmpty(),
    codec = codecName?.takeIf { it.isNotBlank() },
    language = tags?.language?.takeIf { it.isNotBlank() },
    title = tags?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle,
    width = width,
    height = height,
    channels = channels,
    durationSeconds = tags?.duration?.let(::parseDurationSeconds),
)

/** Quality named in the release title, which is the most reliable signal. */
internal fun qualityFromText(text: String?): VideoQuality? {
    if (text == null) return null
    return when {
        Regex("""(?i)(?<![a-z0-9])(2160p|4k)(?![a-z0-9])""").containsMatchIn(text) -> VideoQuality.P2160
        Regex("""(?i)(?<![a-z0-9])(1440p|2k)(?![a-z0-9])""").containsMatchIn(text) -> VideoQuality.P1440
        Regex("""(?i)(?<![a-z0-9])1080p(?![a-z0-9])""").containsMatchIn(text) -> VideoQuality.P1080
        Regex("""(?i)(?<![a-z0-9])720p(?![a-z0-9])""").containsMatchIn(text) -> VideoQuality.P720
        else -> null
    }
}

private fun qualityFromProbe(streams: List<NativeProbeStream>): VideoQuality? = streams.mapNotNull { stream ->
    val width = stream.width ?: return@mapNotNull null
    val height = stream.height ?: return@mapNotNull null
    when {
        width >= 3840 || height >= 2160 -> VideoQuality.P2160
        height >= 1440 -> VideoQuality.P1440
        width >= 1920 || height >= 1080 -> VideoQuality.P1080
        width >= 1280 || height >= 720 -> VideoQuality.P720
        else -> null
    }
}.maxByOrNull { it.ordinal }

private fun qualityFromInfo(info: NativeInfo?): VideoQuality? = when (val quality = info?.quality) {
    null -> null
    in 2160..Int.MAX_VALUE -> VideoQuality.P2160
    in 1440 until 2160 -> VideoQuality.P1440
    in 1080 until 1440 -> VideoQuality.P1080
    in 720 until 1080 -> VideoQuality.P720
    else -> null
}

/** "02:52:35.721000000" -> seconds */
private fun parseDurationSeconds(raw: String): Long? {
    val parts = raw.substringBefore('.').split(':')
    if (parts.size != 3) return null
    val hours = parts[0].trim().toLongOrNull() ?: return null
    val minutes = parts[1].toLongOrNull() ?: return null
    val seconds = parts[2].toLongOrNull() ?: return null
    return hours * 3600 + minutes * 60 + seconds
}

/** TorrServer category from the first digit of the Torznab group. */
internal fun SearchResult.categoryKey(): String? = when (categories.firstOrNull()?.toIntOrNull()?.div(1000)) {
    2 -> "movie"
    5 -> "tv"
    3 -> "audio"
    7 -> "book"
    else -> null
}
