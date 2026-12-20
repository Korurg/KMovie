package com.github.korurg.feature.title.domain

import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.shared.window.MonitorSize

/** One release ranking request with its profile inputs. */
data class TitleRankingRequest(
    /** Jackett result items. */
    val results: List<SearchResult>,
    /** Sort option. */
    val sort: TitleSort,
    /** Descending order. */
    val descending: Boolean,
    /** Monitor size. */
    val monitorSize: MonitorSize?,
    /** Continued season. */
    val targetSeason: Int?,
    /** Stored title id, when known. */
    val titleId: Long?,
)
