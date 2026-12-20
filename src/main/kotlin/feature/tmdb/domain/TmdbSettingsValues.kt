package com.github.korurg.feature.tmdb.domain

/** The editable TMDB settings values read from the configuration. */
data class TmdbSettingsValues(
    /** Whether the integration is switched on. */
    val enabled: Boolean,
    /** API key. */
    val apiKey: String,
    /** Poster cache budget in bytes. */
    val cacheLimitBytes: Long,
)
