package com.github.korurg.feature.title.exception

import com.github.korurg.feature.library.fixture.LibraryFixtureService

/** Product exceptions may not depend on another product's feature. */
class TitleForbiddenExceptionFixture(val library: LibraryFixtureService) : RuntimeException()
