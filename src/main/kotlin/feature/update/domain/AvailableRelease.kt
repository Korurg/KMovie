package com.github.korurg.feature.update.domain

/** Links to the downloadable files of a stable GitHub release. */
data class AvailableRelease(
    /** Release version. */
    val version: AppVersion,
    /** Direct URL of the `kmovie-X.Y.Z.jar` asset. */
    val jarUrl: String,
    /** Direct URL of the `SHA256SUMS` asset. */
    val checksumsUrl: String,
)
