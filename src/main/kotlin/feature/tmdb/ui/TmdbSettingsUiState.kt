package com.github.korurg.feature.tmdb.ui

import com.github.korurg.feature.tmdb.domain.TmdbStatus
import com.github.korurg.feature.tmdb.posters.PosterCacheStats
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.language.Language

/** Immutable state of the TMDB settings screen. */
data class TmdbSettingsUiState(
    /** Whether the integration is switched on. */
    val enabled: Boolean = true,
    /** API key. */
    val apiKey: String = "",
    /** Cache limit text in MiB. */
    val cacheLimit: String = "",
    /** Last connection status. */
    val status: TmdbStatus = TmdbStatus.Unknown,
    /** Whether the connection check is running. */
    val checking: Boolean = false,
    /** Whether the genre reload is running. */
    val loading: Boolean = false,
    /** Current poster cache stats. */
    val stats: PosterCacheStats? = null,
    /** Languages whose genres are stored. */
    val loadedLanguages: Set<Language> = emptySet(),
    /** Last user-visible message. */
    val messageKey: MessageKey? = null,
    /** Whether the message is an error. */
    val messageIsError: Boolean = false,
    /** Whether the typed cache limit is within the allowed range. */
    val limitValid: Boolean = true,
)
