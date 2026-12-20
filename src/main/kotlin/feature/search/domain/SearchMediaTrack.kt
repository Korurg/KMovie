package com.github.korurg.feature.search.domain

/** One ffprobe track of a release, mirrored for the search feature. */
data class SearchMediaTrack(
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
