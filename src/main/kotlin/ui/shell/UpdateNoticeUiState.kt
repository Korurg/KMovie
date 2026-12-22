package com.github.korurg.ui.shell

import com.github.korurg.feature.update.domain.DownloadProgress
import com.github.korurg.shared.i18n.MessageKey

/** State of the update card in the bottom-right corner of the shell. */
data class UpdateNoticeUiState(
    /** Version of the available update. */
    val version: String,
    /** Whether the update is being downloaded. */
    val downloading: Boolean = false,
    /** Current download progress, when the card is downloading. */
    val progress: DownloadProgress? = null,
    /** User-facing error message, when the card shows a failure. */
    val errorMessageKey: MessageKey? = null,
    /** Whether the failed step can be retried. */
    val canRetry: Boolean = false,
)
