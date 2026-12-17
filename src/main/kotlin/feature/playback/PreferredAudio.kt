package com.github.korurg.feature.playback

/** The preferred studio and the file-local audio track index chosen at launch. */
data class PreferredAudio(
    /** Studio ID. */
    val studioId: Long?,
    /** Track index. */
    val trackIndex: Int?,
)
