package com.github.korurg.database.domain

import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType

/** A cached "popular" payload of one media type and language. */
data class TmdbPopularCacheRecord(
    val media: MediaType,
    val language: Language,
    val payload: String,
    val fetchedAt: Long,
)
