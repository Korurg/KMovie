package com.github.korurg.database.domain.tmdb

/** How long a popular list is trusted before TMDB is asked again (three days). */
const val POPULAR_TTL_MILLIS: Long = 3L * 24 * 60 * 60 * 1000
