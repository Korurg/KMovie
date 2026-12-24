package com.github.korurg.feature.home.ui

import com.github.korurg.feature.search.ui.searchFixtureInternal

/** An orchestrator entry point may not depend on another product's internal UI. */
fun homeForbiddenInternalFixturePage() {
    searchFixtureInternal()
}
