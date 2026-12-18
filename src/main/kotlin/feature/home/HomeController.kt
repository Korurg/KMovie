package com.github.korurg.feature.home

import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.feature.tmdb.TmdbGenreLoader
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.ui.MessageKey
import io.github.oshai.kotlinlogging.KotlinLogging
import java.util.concurrent.atomic.AtomicLong

private val logger = KotlinLogging.logger {}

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
    /** Only the latest load may publish its result or clear the loading flag. */
    private val popularGeneration = AtomicLong(0)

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
     * The cache is per language, so switching the language clears the previous rails
     * and reloads them. A refresh failure with a stale cache keeps those lists on
     * screen; without one it surfaces as [TmdbState.popularError].
     */
    suspend fun loadPopular(language: Language) {
        if (!tmdbAvailable) return
        val generation = popularGeneration.incrementAndGet()
        tmdbState.popularLoading = true
        val outcome = runCatchingCancellable {
            if (tmdbState.popularLanguage != language) {
                // A failed switch must not leave the previous language's rails on screen.
                tmdbState.popularMovies = emptyList()
                tmdbState.popularSeries = emptyList()
            }
            popularService.popular(MediaType.MOVIE, language) to
                popularService.popular(MediaType.TV, language)
        }
        try {
            outcome.onSuccess { (movies, series) ->
                if (generation != popularGeneration.get()) return@onSuccess
                tmdbState.popularMovies = movies
                tmdbState.popularSeries = series
                tmdbState.popularLanguage = language
                // Kept on failure until the retry succeeds: the error stays readable while
                // the background retry is in flight instead of flickering away.
                tmdbState.popularError = null
            }.onFailure { error ->
                val current = generation == popularGeneration.get()
                if (error is TmdbUnreachableException) {
                    logger.warn(error) { "tmdb: cannot load the popular rails" }
                    if (current) tmdbState.popularError = MessageKey.TMDB_UNREACHABLE
                } else {
                    logger.error(error) { "tmdb: popular load failed unexpectedly" }
                    if (current) tmdbState.popularError = MessageKey.TMDB_POPULAR_FAILED
                }
            }
        } finally {
            if (generation == popularGeneration.get()) tmdbState.popularLoading = false
        }
    }
}
