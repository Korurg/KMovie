package com.github.korurg.feature.jackett.domain

/** One configured Jackett indexer offered for the per-connection priority list. */
data class JackettIndexerInfo(
    val id: String,
    val title: String,
    /** Jackett type: `public`, `semi-private` or `private`. */
    val type: String,
)
