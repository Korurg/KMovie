package com.github.korurg.feature.home.ui

import com.github.korurg.feature.search.ui.SearchFixtureStateHolder

/** An orchestrator entry point may not depend on another product's state holder. */
fun homeForbiddenStateHolderFixturePage(holder: SearchFixtureStateHolder): SearchFixtureStateHolder = holder
