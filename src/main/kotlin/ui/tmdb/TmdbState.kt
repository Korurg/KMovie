package com.github.korurg.ui.tmdb

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.korurg.shared.media.MediaType
import com.github.korurg.tmdb.domain.TmdbTitle
import com.github.korurg.tmdb.domain.TmdbTitleDetails

/**
 * TMDB half of the search screen, and the home screen's popular rail.
 *
 * Kept above the screen switcher for the same reason [com.github.korurg.ui.search.SearchState]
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

    var suggestions by mutableStateOf<List<TmdbTitle>>(emptyList())
    var searching by mutableStateOf(false)
    var searchError by mutableStateOf<String?>(null)

    /** Title opened in the item view; `null` shows the suggestion list. */
    var openedTitle by mutableStateOf<TmdbTitle?>(null)
    var openedDetails by mutableStateOf<TmdbTitleDetails?>(null)
    var detailsLoading by mutableStateOf(false)
    var detailsError by mutableStateOf<String?>(null)

    /** Suggestion under the cursor, shown by the preview panel; `null` before any. */
    var previewedTitle by mutableStateOf<TmdbTitle?>(null)

    /** Genres of the current UI language, keyed by TMDB genre id. */
    var genreNames by mutableStateOf<Map<Int, String>>(emptyMap())

    /** Home screen: popular films and series, loaded once per session. */
    var popularMovies by mutableStateOf<List<TmdbTitle>>(emptyList())
    var popularSeries by mutableStateOf<List<TmdbTitle>>(emptyList())
    var popularLoading by mutableStateOf(false)
    var popularLoaded by mutableStateOf(false)
    var popularError by mutableStateOf<String?>(null)

    /** Scroll position of the popular rails, kept across navigation. */
    val moviesListState = LazyListState()
    val seriesListState = LazyListState()
    val suggestionsListState = LazyListState()

    fun resetDetails() {
        openedDetails = null
        detailsError = null
    }
}

/** "Film" or "Series" label key for a media type. */
fun MediaType.labelKey(): String = when (this) {
    MediaType.MOVIE -> "mediaMovie"
    MediaType.TV -> "mediaSeries"
}
