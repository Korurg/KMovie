package com.github.korurg.feature.title.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.ui.MessageKey

/**
 * TMDB half of the search screen, and the home screen's popular rail.
 *
 * Kept above the screen switcher for the same reason [com.github.korurg.feature.search.ui.SearchState]
 * is: the screens leave composition on navigation, and coming back must not throw
 * away suggestions the user was looking at.
 */
class TmdbState {
    /** Source the search screen will use for the next query. */
    var source by mutableStateOf(SearchSource.JACKETT)

    /** True once the user picked a source by hand; the default must not override it. */
    var sourceChosen by mutableStateOf(false)

    /** Query the current [suggestions] belong to. */
    var appliedQuery by mutableStateOf("")

    /** Suggestions. */
    var suggestions by mutableStateOf<List<TmdbTitle>>(emptyList())

    /** Whether searching. */
    var searching by mutableStateOf(false)

    /** Search error. */
    var searchError by mutableStateOf<MessageKey?>(null)

    /** Suggestion under the cursor, shown by the preview panel; `null` before any. */
    var previewedTitle by mutableStateOf<TmdbTitle?>(null)

    /** Genres of the current UI language, keyed by TMDB genre id. */
    var genreNames by mutableStateOf<Map<Int, String>>(emptyMap())

    /** Home screen: popular films and series, loaded once per session. */
    var popularMovies by mutableStateOf<List<TmdbTitle>>(emptyList())

    /** Popular series. */
    var popularSeries by mutableStateOf<List<TmdbTitle>>(emptyList())

    /** Popular loading. */
    var popularLoading by mutableStateOf(false)

    /** Popular error. */
    var popularError by mutableStateOf<MessageKey?>(null)

    /** Language the loaded popular rails belong to; `null` before the first load. */
    var popularLanguage by mutableStateOf<Language?>(null)

    /** Scroll position of the popular rails, kept across navigation. */
    val moviesListState = LazyListState()

    /** Series list state. */
    val seriesListState = LazyListState()

    /** Suggestions list state. */
    val suggestionsListState = LazyListState()
}

/** "Film" or "Series" label key for a media type. */
fun MediaType.labelKey(): String = when (this) {
    MediaType.MOVIE -> "mediaMovie"
    MediaType.TV -> "mediaSeries"
}
