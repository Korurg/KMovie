package com.github.korurg.ui.widgets

/** Display state of the update notification card. */
data class UpdateNotificationModel(
    /** Version of the available update. */
    val version: String,
    /** Whether the update is being downloaded. */
    val downloading: Boolean = false,
    /** Download completion from 0 to 1, or `null` when unknown. */
    val progressFraction: Float? = null,
    /** Downloaded bytes caption, or `null` when the total is unknown. */
    val progressText: String? = null,
    /** User-facing failure message, or `null` when the update is available. */
    val errorMessage: String? = null,
    /** Whether the failed step can be retried. */
    val canRetry: Boolean = false,
)
