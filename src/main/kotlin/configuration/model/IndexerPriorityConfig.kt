package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/**
 * Per-connection indexer priority: when enabled, search asks a small batch of indexers
 * at a time in [order], moving to the next batch only when the previous one returned nothing.
 */
@Serializable
data class IndexerPriorityConfig(
    val enabled: Boolean = false,
    val batchSize: Int = DEFAULT_BATCH_SIZE,
    val order: List<String> = emptyList(),
) {
    companion object {
        const val DEFAULT_BATCH_SIZE = 3
        const val MIN_BATCH_SIZE = 1
        const val MAX_BATCH_SIZE = 10

        fun normalizedBatchSize(value: Int): Int = value.coerceIn(MIN_BATCH_SIZE, MAX_BATCH_SIZE)
    }
}
