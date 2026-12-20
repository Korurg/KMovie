package com.github.korurg.feature.search.mapper

import com.github.korurg.feature.jackett.domain.FilterOption
import com.github.korurg.feature.search.domain.SearchFilterOption

/** Maps a Jackett filter option into the search model. */
object SearchFilterOptionMapper {
    /** Converts one filter option. */
    fun <T> map(option: FilterOption<T>): SearchFilterOption<T> = SearchFilterOption(option.value, option.available)
}
