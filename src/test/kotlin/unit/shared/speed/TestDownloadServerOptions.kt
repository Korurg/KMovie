package com.github.korurg.unit.shared.speed

/** Options of the local download server used by speed tests. */
data class TestDownloadServerOptions(
    val bodyBytes: Long,
    val contentType: String = "application/octet-stream",
    val status: String = "200 OK",
    val chunkBytes: Int = 64 * 1024,
    val chunkDelayMillis: Long = 0,
    val declaredLength: Long? = bodyBytes,
    val sendBytes: Long = bodyBytes,
)
