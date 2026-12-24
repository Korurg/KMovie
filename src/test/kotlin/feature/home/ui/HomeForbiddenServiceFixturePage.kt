package com.github.korurg.feature.home.ui

import com.github.korurg.feature.library.fixture.LibraryFixtureService

/** An orchestrator entry point may not depend on another product's service. */
fun homeForbiddenServiceFixturePage(service: LibraryFixtureService): LibraryFixtureService = service
