package com.github.korurg.feature.update.ui

import com.github.korurg.feature.update.domain.DownloadProgress
import com.github.korurg.feature.update.domain.UpdatePhase
import com.github.korurg.shared.i18n.MessageKey

/** Immutable state of the updates settings screen. */
data class UpdatesSettingsUiState(
    /** Running application version, or `dev` outside a release JAR. */
    val currentVersion: String = "dev",
    /** Whether the app checks for updates on startup. */
    val checkOnStartup: Boolean = true,
    /** Current update lifecycle phase. */
    val phase: UpdatePhase = UpdatePhase.IDLE,
    /** Latest stable release reported by GitHub. */
    val latestVersion: String? = null,
    /** Local path saved by a completed dev download, or `null` otherwise. */
    val downloadedPath: String? = null,
    /** Progress of the current JAR download. */
    val progress: DownloadProgress? = null,
    /** User-facing error message for a failed step. */
    val errorMessageKey: MessageKey? = null,
    /** Whether the failed step can be retried. */
    val canRetry: Boolean = false,
)
