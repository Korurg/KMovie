package com.github.korurg.feature.title.domain

import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.video.VideoQuality

/** Filtered and ranked releases with the options the filter rows offer. */
data class TitleReleaseResponse(
    /** Items. */
    val items: List<SearchResult> = emptyList(),
    /** Categories. */
    val categories: List<TitleFilterOption<String>> = emptyList(),
    /** Voices. */
    val voices: List<TitleFilterOption<String>> = emptyList(),
    /** Qualities. */
    val qualities: List<TitleFilterOption<VideoQuality>> = VideoQuality.entries
        .filter { it != VideoQuality.UNKNOWN }.map { TitleFilterOption(it, false) },
    /** Seasons. */
    val seasons: List<TitleFilterOption<Int>> = emptyList(),
)
