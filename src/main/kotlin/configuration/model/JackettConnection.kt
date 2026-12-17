package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/**
 * One Jackett connection in the ordered list. The list order is the search priority:
 * a lower entry is tried only when every entry above it is unavailable.
 */
@Serializable
sealed interface JackettConnection {
    /** Identifier. */
    val id: String

    /** Name. */
    val name: String

    /** Indexer priority. */
    val indexerPriority: IndexerPriorityConfig
}
