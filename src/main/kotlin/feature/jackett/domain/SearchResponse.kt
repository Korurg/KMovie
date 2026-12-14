package com.github.korurg.feature.jackett.domain

import com.github.korurg.shared.video.VideoQuality

/** A filtered and sorted search together with the options the filter rows offer. */
data class SearchResponse(
    val items: List<SearchResult> = emptyList(),
    val categories: List<FilterOption<String>> = emptyList(),
    val voices: List<FilterOption<String>> = emptyList(),
    val qualities: List<FilterOption<VideoQuality>> = VideoQuality.entries
        .filter { it != VideoQuality.UNKNOWN }.map { FilterOption(it, false) },
    val seasons: List<FilterOption<Int>> = emptyList(),
    val failedIndexers: List<String> = emptyList(),
    val totalResults: Int = 0,
)
