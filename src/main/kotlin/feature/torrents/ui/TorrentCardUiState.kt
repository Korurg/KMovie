package com.github.korurg.feature.torrents.ui

/** Visual state of one torrent card. */
data class TorrentCardUiState(
    /** Whether expanded. */
    val expanded: Boolean,
    /** Tracker. */
    val tracker: String? = null,
    /** Quality. */
    val quality: String? = null,
    /** Added ago. */
    val addedAgo: String? = null,
    /** Progress by path. */
    val progressByPath: Map<String, Int> = emptyMap(),
)
