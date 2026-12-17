package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/**
 * Per-connection indexer priority: when enabled, search asks a small batch of indexers
 * at a time in [order], moving to the next batch only when the previous one returned nothing.
 */
@Serializable
data class IndexerPriorityConfig(
    /** Whether enabled. */
    val enabled: Boolean = false,
    /** Batch size. */
    val batchSize: Int = DEFAULT_BATCH_SIZE,
    val order: List<String> = emptyList(),
) {
    companion object {
        /** Default batch size. */
        const val DEFAULT_BATCH_SIZE = 3

        /** Min batch size. */
        const val MIN_BATCH_SIZE = 1

        /** Max batch size. */
        const val MAX_BATCH_SIZE = 10

        fun normalizedBatchSize(value: Int): Int = value.coerceIn(MIN_BATCH_SIZE, MAX_BATCH_SIZE)
    }
}
