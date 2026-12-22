package com.github.korurg.feature.library.domain

/**
 * Outcome of adding a release to the library.
 *
 * The failure is typed; the screen maps it to its message key at the UI edge.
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
        /** Failure reason. */
        val reason: LibraryFailure,
    ) : LibraryResult
}
