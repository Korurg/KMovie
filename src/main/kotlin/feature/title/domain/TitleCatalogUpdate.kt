package com.github.korurg.feature.title.domain

/** Identifies the open title whose stored catalog details were refreshed in the background. */
data class TitleCatalogUpdate(
    /** Stable key shared with [TitleLoadResult.catalogKey]. */
    val key: String,
)
