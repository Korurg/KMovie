package com.github.korurg.feature.search.domain

import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.video.VideoQuality

/** A filtered and sorted search together with the options the filter rows offer. */
data class SearchResponse(
    /** Items. */
    val items: List<SearchResult> = emptyList(),
    /** Categories. */
    val categories: List<SearchFilterOption<String>> = emptyList(),
    /** Voices. */
    val voices: List<SearchFilterOption<String>> = emptyList(),
    /** Qualities. */
    val qualities: List<SearchFilterOption<VideoQuality>> = defaultQualityOptions(),
    /** Seasons. */
    val seasons: List<SearchFilterOption<Int>> = emptyList(),
    /** Failed indexers. */
    val failedIndexers: List<String> = emptyList(),
    /** Total results. */
    val totalResults: Int = 0,
)

private fun defaultQualityOptions(): List<SearchFilterOption<VideoQuality>> = VideoQuality.entries
    .filter { it != VideoQuality.UNKNOWN }
    .map { SearchFilterOption(it, false) }
