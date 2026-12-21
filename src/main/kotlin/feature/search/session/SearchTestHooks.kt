package com.github.korurg.feature.search.session

import com.github.korurg.feature.search.ui.SearchStateHolder
import com.github.korurg.shared.window.MonitorSize
import kotlinx.coroutines.flow.first

/** Runs one search immediately; used by tests to drive the holder without Compose. */
internal suspend fun SearchStateHolder.runSearch(query: String, monitorSize: MonitorSize? = null) {
    searchPipeline.runSearch(query, monitorSize)
}

/** Increments the refresh generation and runs the search; used by tests. */
internal suspend fun SearchStateHolder.refreshSearch(query: String, monitorSize: MonitorSize? = null) {
    val generation = state.value.refreshGeneration + 1
    searchPipeline.onRefresh()
    state.first { it.refreshGeneration == generation && it.lastRunKey?.generation == generation && !it.loading }
    searchPipeline.runSearch(query, monitorSize)
}
