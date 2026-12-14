package com.github.korurg.feature.library

/**
 * Outcome of adding a release to the library.
 *
 * [Failed.messageKey] is an i18n key, not text: the screen localizes it at its edge.
 */
sealed interface LibraryResult {
    data class Added(
        val torrentHash: String,
        val filePath: String,
        val fileId: Int,
    ) : LibraryResult

    data class Failed(val messageKey: String) : LibraryResult
}
