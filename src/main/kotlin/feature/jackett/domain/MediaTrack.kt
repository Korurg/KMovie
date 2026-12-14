package com.github.korurg.feature.jackett.domain

import kotlinx.serialization.Serializable

/** A track from the Jackett ffprobe response. */
@Serializable
data class MediaTrack(
    val kind: String,
    val codec: String? = null,
    val language: String? = null,
    val title: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val channels: Int? = null,
    val durationSeconds: Long? = null,
)
