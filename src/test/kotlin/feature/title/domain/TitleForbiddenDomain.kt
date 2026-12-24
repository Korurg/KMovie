package com.github.korurg.feature.title.domain

import com.github.korurg.feature.library.domain.LibraryFixtureDomain

/** Product domain may not depend on another product's domain directly. */
class TitleForbiddenDomain(val domain: LibraryFixtureDomain)
