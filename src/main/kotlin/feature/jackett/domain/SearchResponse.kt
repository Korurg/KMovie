package com.github.korurg.feature.jackett.domain

import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.video.VideoQuality

/** A filtered and sorted search together with the options the filter rows offer. */
data class SearchResponse(
    /** Items. */
    val items: List<SearchResult> = emptyList(),
    /** Categories. */
    val categories: List<FilterOption<String>> = emptyList(),
    /** Voices. */
    val voices: List<FilterOption<String>> = emptyList(),
    /** Qualities. */
    val qualities: List<FilterOption<VideoQuality>> = VideoQuality.entries
        .filter { it != VideoQuality.UNKNOWN }.map { FilterOption(it, false) },
    /** Seasons. */
    val seasons: List<FilterOption<Int>> = emptyList(),
    /** Failed indexers. */
    val failedIndexers: List<String> = emptyList(),
    /** Total results. */
    val totalResults: Int = 0,
)
