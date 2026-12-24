package com.github.korurg.feature.episodes.ui

import com.github.korurg.feature.search.ui.searchFixtureHost

/** A non-orchestrator entry point may not compose another product feature. */
fun episodesForbiddenFixturePage() {
    searchFixtureHost()
}
