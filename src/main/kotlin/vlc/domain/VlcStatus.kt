package com.github.korurg.vlc.domain


/**
 * The few fields of VLC's `GET /requests/status.xml` that matter for resume.
 *
 * [time] is the playhead in seconds and [length] the media duration; both are `0`
 * when VLC does not know them yet (right after start, for example). [position] is
 * VLC's own 0..1 fraction, kept for the case where [length] is missing.
 */
data class VlcStatus(
    val state: String,
    val time: Int,
    val length: Int,
    val position: Float,
) {
    val isPlaying: Boolean get() = state == "playing"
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

    /** Stopped, or within the last couple of seconds: nothing left to resume to. */
    val isFinished: Boolean
        get() = length > 0 && resumeSeconds >= length - FINISH_MARGIN_SECONDS

    companion object {
        private const val FINISH_MARGIN_SECONDS = 2
    }
}

private fun xmlTag(xml: String, tag: String): String? =
    Regex("<$tag>(.*?)</$tag>", RegexOption.DOT_MATCHES_ALL)
        .find(xml)?.groupValues?.get(1)?.trim()

/**
 * Parses the status document. VLC omits tags while idle, so every field falls back
 * to a neutral value instead of failing the whole read.
 */
fun parseVlcStatus(xml: String): VlcStatus = VlcStatus(
    state = xmlTag(xml, "state")?.lowercase().orEmpty(),
    time = xmlTag(xml, "time")?.toIntOrNull() ?: 0,
    length = xmlTag(xml, "length")?.toIntOrNull() ?: 0,
    position = xmlTag(xml, "position")?.toFloatOrNull() ?: 0f,
)
