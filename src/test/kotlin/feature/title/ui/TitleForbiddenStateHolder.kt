package com.github.korurg.feature.title.ui

import com.github.korurg.feature.library.fixture.LibraryFixtureService

/** A state holder may not depend on another product's service. */
class TitleForbiddenStateHolder(val library: LibraryFixtureService)
