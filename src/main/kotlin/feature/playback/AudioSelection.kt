package com.github.korurg.feature.playback

import com.github.korurg.feature.playback.domain.VlcAudioStream
import com.github.korurg.feature.playback.domain.VlcStatus

/**
 * Folds one VLC status into the known audio selection.
 *
 * The HTTP interface never says which stream is playing (verified against VLC
 * 3.0): it lists the streams and marks the ones whose decoder was created at
 * least once through `Decoded channels`. The first status of a session carries
 * exactly one decoded audio stream — the one VLC started with — so that stream
 * is the selection whatever the launch asked for. A stream that decodes later
 * than the others is the one the viewer switched to; the mark is sticky, so
 * only the first switch away from the initial stream can be told apart this
 * way, and every later one leaves the selection where it is.
 *
 * [initialAudioTrackIndex] is the 0-based audio position passed at launch, when
 * known: it confirms the first decoded stream instead of guessing it.
 */
fun nextAudioSelection(
    previousStreams: List<VlcAudioStream>,
    previousSelected: VlcAudioStream?,
    status: VlcStatus,
    initialAudioTrackIndex: Int? = null,
): VlcAudioStream? {
    val streams = status.audioStreams
    if (streams.isEmpty()) return previousSelected
    if (previousSelected == null) {
        val expected = initialAudioTrackIndex?.let { streams.getOrNull(it) }
        if (expected != null && expected.decoded) return expected
        val decoded = streams.filter { it.decoded }
        return decoded.singleOrNull()
    }
    val knownDecoded = previousStreams.filter { it.decoded }.map { it.streamIndex }.toSet()
    val newlyDecoded = streams.filter { it.decoded && it.streamIndex !in knownDecoded }
    val switch = newlyDecoded.singleOrNull()
    return if (switch != null && switch.streamIndex != previousSelected.streamIndex) switch else previousSelected
}
