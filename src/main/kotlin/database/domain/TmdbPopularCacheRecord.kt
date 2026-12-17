package com.github.korurg.database.domain

import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType

/** A cached "popular" payload of one media type and language. */
data class TmdbPopularCacheRecord(
    /** Media. */
    val media: MediaType,
    /** Language. */
    val language: Language,
    /** Payload. */
    val payload: String,
    /** Fetched at. */
    val fetchedAt: Long,
)
