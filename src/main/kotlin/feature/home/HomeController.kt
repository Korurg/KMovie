package com.github.korurg.feature.home

import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.feature.tmdb.TmdbGenreLoader
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.ui.MessageKey
import kotlinx.coroutines.CancellationException

/**
 * The home screen's data pipelines, apart from its layout.
 *
 * Three independent loads — the continue-watching rail, the genre catalog and the
 * popular rails — each optional, so the screen stays readable and the failure paths
 * are in one place instead of eight injected services inside a composable.
 */
class HomeController(
    private val feed: ContinueWatchingFeed,
    private val tmdbService: TmdbService,
    private val popularService: PopularTmdbService,
    private val genreLoader: TmdbGenreLoader,
    private val tmdbState: TmdbState,
) {
    /** `true` when the TMDB half is usable; the screen reads it for its rails. */
    val tmdbAvailable: Boolean get() = tmdbService.available

    /** The continue-watching rail; a failure answers an empty rail, never an error. */
    suspend fun loadContinueWatching(): List<ContinueWatchingItem> = feed.load()

    /** Genres of [language] for the rails, refreshed in the background when missing. */
    fun loadGenres(language: Language) {
        if (!tmdbAvailable) return
        tmdbState.genreNames = genreLoader.genreNames(language)
        genreLoader.refreshInBackground()
    }

    /**
     * The popular rails from the database cache, refreshed at most every three days.
     *
     * The cache is per language, so switching the language reloads the rails; a failed
     * refresh keeps the cached lists and shows the error beside them.
     */
    suspend fun loadPopular(language: Language) {
        if (!tmdbAvailable || tmdbState.popularLoading) return
        tmdbState.popularLoading = true
        tmdbState.popularError = null
        try {
            tmdbState.popularMovies = popularService.popular(MediaType.MOVIE, language)
            tmdbState.popularSeries = popularService.popular(MediaType.TV, language)
        } catch (e: CancellationException) {
            throw e
        } catch (_: TmdbUnreachableException) {
            tmdbState.popularError = MessageKey.TMDB_UNREACHABLE
        } catch (_: Exception) {
            tmdbState.popularError = MessageKey.TMDB_POPULAR_FAILED
        } finally {
            tmdbState.popularLoading = false
        }
    }
}
