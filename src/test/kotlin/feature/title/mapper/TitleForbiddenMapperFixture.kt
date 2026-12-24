package com.github.korurg.feature.title.mapper

import com.github.korurg.feature.library.fixture.LibraryFixtureService

/** An orchestrator mapper may not depend on another product's service. */
class TitleForbiddenMapperFixture(val library: LibraryFixtureService)
