package com.github.korurg.feature.title.mapper

import com.github.korurg.feature.jackett.domain.FilterOption
import com.github.korurg.feature.jackett.domain.SearchResponse
import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.feature.title.domain.TitleFilterOption
import com.github.korurg.feature.title.domain.TitleReleaseResponse
import com.github.korurg.feature.title.domain.TitleSort
import com.github.korurg.shared.release.ReleaseSort
import com.github.korurg.shared.release.SearchResult

/** Maps a Jackett page with its ranked item order to the title card's response model. */
fun SearchResponse.toTitleReleaseResponse(ordered: List<SearchResult> = items): TitleReleaseResponse =
    TitleReleaseResponse(
        items = ordered,
        categories = categories.map { it.toModel() },
        voices = voices.map { it.toModel() },
        qualities = qualities.map { it.toModel() },
        seasons = seasons.map { it.toModel() },
    )

/** Maps the title card sort to the Jackett sort. */
fun TitleSort.toJackettSort(): SortOption = when (this) {
    TitleSort.RECOMMENDED -> SortOption.RECOMMENDED
    TitleSort.PEERS -> SortOption.PEERS
    TitleSort.SIZE -> SortOption.SIZE
    TitleSort.QUALITY -> SortOption.QUALITY
}

/** Maps the title card sort to the shared ranking order. */
fun TitleSort.toReleaseSort(): ReleaseSort = when (this) {
    TitleSort.RECOMMENDED -> ReleaseSort.RECOMMENDED
    TitleSort.PEERS -> ReleaseSort.PEERS
    TitleSort.SIZE -> ReleaseSort.SIZE
    TitleSort.QUALITY -> ReleaseSort.QUALITY
}

private fun <T> FilterOption<T>.toModel(): TitleFilterOption<T> = TitleFilterOption(value, available)
