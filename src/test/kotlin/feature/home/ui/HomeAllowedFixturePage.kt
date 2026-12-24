package com.github.korurg.feature.home.ui

import com.github.korurg.feature.search.domain.SearchFixtureDomain
import com.github.korurg.feature.search.ui.searchFixtureHost

/** An orchestrator entry point may compose another product's public host and domain. */
fun homeAllowedFixturePage(target: SearchFixtureDomain): SearchFixtureDomain {
    searchFixtureHost()
    return target
}
