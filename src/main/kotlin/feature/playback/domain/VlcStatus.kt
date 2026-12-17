package com.github.korurg.feature.playback.domain

/**
 * The few fields of VLC's `GET /requests/status.xml` that matter for resume.
 *
 * [time] is the playhead in seconds and [length] the media duration; both are `0`
 * when VLC does not know them yet (right after start, for example). [position] is
 * VLC's own 0..1 fraction, kept for the case where [length] is missing.
 */
data class VlcStatus(
    /** State. */
    val state: String,
    val time: Int,
    val length: Int,
    val position: Float,
    /** Audio streams of the playing input, in `Stream N` order. */
    val audioStreams: List<VlcAudioStream> = emptyList(),
) {
    /** Whether playing. */
    val isPlaying: Boolean get() = state == "playing"

    /** Whether stopped. */
    val isStopped: Boolean get() = state == "stopped"

    /**
     * Playhead for resume: [time] when the container length is known, otherwise
     * reconstructed from [position]. VLC resets `time` to 0 on stop, so callers
     * must not treat a stopped status as authoritative.
     */
    val resumeSeconds: Int
        get() = when {
            time > 0 -> time
            length > 0 && position > 0f -> (length * position).toInt()
            else -> 0
        }
}
