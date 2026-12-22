package com.github.korurg.feature.update.domain

/** User-visible update failure; [retryable] tells whether repeating can help. */
enum class UpdateError(val retryable: Boolean) {
    /** GitHub could not be reached or returned no valid stable release. */
    CHECK_FAILED(true),

    /** The JAR or checksum file could not be downloaded. */
    DOWNLOAD_FAILED(true),

    /** The downloaded JAR does not match SHA256SUMS. */
    CHECKSUM_MISMATCH(true),

    /** The verified JAR could not be written or moved into place. */
    INSTALL_FAILED(true),

    /** Running outside a versioned release JAR, so installation is unavailable. */
    NOT_SUPPORTED(false),

    /** The directory of the running JAR is not writable. */
    NOT_WRITABLE(false),
}
