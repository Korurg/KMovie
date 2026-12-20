package com.github.korurg.feature.library.domain

/**
 * Outcome of adding a release to the library.
 *
 * [Failed.messageKey] is an i18n key, not text: the screen localizes it at its edge.
 */
sealed interface LibraryResult {
    data class Added(
        /** Torrent hash. */
        val torrentHash: String,
        /** File path. */
        val filePath: String,
        /** File ID. */
        val fileId: Int,
    ) : LibraryResult

    data class Failed(
        /** Message key. */
        val messageKey: String,
    ) : LibraryResult
}
