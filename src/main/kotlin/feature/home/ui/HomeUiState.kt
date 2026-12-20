package com.github.korurg.feature.home.ui

import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.feature.home.domain.HomePopularTitle
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.language.Language

/** Immutable snapshot of everything the home screen renders. */
data class HomeUiState(
    /** Continue-watching cards. */
    val continueWatching: List<ContinueWatchingItem> = emptyList(),
    /** Whether the continue-watching rail is loading. */
    val loadingContinue: Boolean = true,
    /** Popular films. */
    val popularMovies: List<HomePopularTitle> = emptyList(),
    /** Popular series. */
    val popularSeries: List<HomePopularTitle> = emptyList(),
    /** Whether the popular rails are loading. */
    val popularLoading: Boolean = false,
    /** Popular load error, shown with a retry button. */
    val popularError: MessageKey? = null,
    /** Language the popular rails belong to; `null` before the first successful load. */
    val popularLanguage: Language? = null,
    /** Whether TMDB is usable on this screen. */
    val tmdbAvailable: Boolean = false,
    /** Genres of the current language, keyed by TMDB genre id. */
    val genreNames: Map<Int, String> = emptyMap(),
)
