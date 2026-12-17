package com.github.korurg.feature.playback.domain

/**
 * One audio stream VLC lists for the playing input.
 *
 * The number is VLC's `Stream N` category index (video is `Stream 0`, audio
 * follows) and the number the HTTP `audio_track` command expects. [title] is
 * the stream's `Description` — the title tag remuxers and trackers write in,
 * which is where the studio name lives. [decoded] marks a stream whose decoder
 * was created at least once; the interface never says which stream is playing,
 * so this is the only trace a mid-playback switch leaves.
 */
data class VlcAudioStream(
    /** Stream index. */
    val streamIndex: Int,
    val title: String?,
    /** Language. */
    val language: String?,
    /** Codec. */
    val codec: String?,
    val decoded: Boolean,
)
