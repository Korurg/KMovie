package com.github.korurg.feature.title.fixture

import com.github.korurg.feature.library.domain.LibraryFixtureDomain
import com.github.korurg.feature.library.fixture.LibraryFixtureService

/** An orchestrator service may use another product's service and public domain. */
class TitleAllowedFixtureService(val library: LibraryFixtureService, val domain: LibraryFixtureDomain)
