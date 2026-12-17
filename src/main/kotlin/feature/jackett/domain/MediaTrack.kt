package com.github.korurg.feature.jackett.domain

import kotlinx.serialization.Serializable

/** A track from the Jackett ffprobe response. */
@Serializable
data class MediaTrack(
    /** Kind. */
    val kind: String,
    /** Codec. */
    val codec: String? = null,
    /** Language. */
    val language: String? = null,
    /** Title. */
    val title: String? = null,
    /** Width. */
    val width: Int? = null,
    /** Height. */
    val height: Int? = null,
    /** Channels. */
    val channels: Int? = null,
    /** Duration seconds. */
    val durationSeconds: Long? = null,
)
