package com.github.korurg.feature.episodes.domain

/** Identifies the open title whose stored episode catalog was refreshed in the background. */
data class EpisodeCatalogUpdate(
    /** Stable key shared with the card's catalog key, such as `tv:95396`. */
    val key: String,
)
