package com.github.korurg.feature.jackett.domain

/** Per-connection indexer priority settings shown in the Jackett settings screen. */
data class IndexerPriorityUi(
    /** Whether enabled. */
    val enabled: Boolean = false,
    /** Batch size. */
    val batchSize: Int = DEFAULT_BATCH_SIZE,
    /** Order. */
    val order: List<String> = emptyList(),
) {
    companion object {
        /** Default batch size. */
        const val DEFAULT_BATCH_SIZE = 3

        /** Min batch size. */
        const val MIN_BATCH_SIZE = 1

        /** Max batch size. */
        const val MAX_BATCH_SIZE = 10
    }
}
