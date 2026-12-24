package com.github.korurg.feature.episodes.fixture

import com.github.korurg.feature.library.fixture.LibraryFixtureService

/** A product feature that is not an orchestrator cannot call another product feature. */
class EpisodesForbiddenFixtureService(val library: LibraryFixtureService)
