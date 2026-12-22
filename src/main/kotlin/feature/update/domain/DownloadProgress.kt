package com.github.korurg.feature.update.domain

/** Bytes written while downloading a new JAR. */
data class DownloadProgress(
    /** Bytes written so far. */
    val downloadedBytes: Long,
    /** Total size reported by the server, or `null` when it is unknown. */
    val totalBytes: Long? = null,
) {
    /** Completion between 0 and 1, or `null` without a known positive total. */
    val fraction: Float?
        get() = totalBytes
            ?.takeIf { it > 0 }
            ?.let { total -> (downloadedBytes.toDouble() / total).coerceIn(0.0, 1.0).toFloat() }
}
