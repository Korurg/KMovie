package com.github.korurg.feature.update.domain

import java.nio.file.Path

/** Snapshot of the update service for settings and the shell notification. */
data class UpdateState(
    /** Current lifecycle phase. */
    val phase: UpdatePhase = UpdatePhase.IDLE,
    /** Running release version, or `null` outside a versioned release JAR. */
    val currentVersion: AppVersion? = null,
    /** Latest stable release reported by GitHub. */
    val latestVersion: AppVersion? = null,
    /** Progress of the current JAR download. */
    val progress: DownloadProgress? = null,
    /** Failure when [phase] is [UpdatePhase.FAILED]. */
    val error: UpdateError? = null,
    /** Verified JAR saved by a dev download when [phase] is [UpdatePhase.DOWNLOADED]. */
    val downloadedJar: Path? = null,
)
