package com.github.korurg.feature.home

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.feature.home.domain.HomePopularResult
import com.github.korurg.feature.home.mapper.toHomePopularTitle
import com.github.korurg.feature.tmdb.TmdbGenreService
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.popular.PopularTmdbService
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val logger = KotlinLogging.logger {}

/**
 * The home screen's data pipelines, apart from its layout.
 *
 * Three independent loads — the continue-watching rail, the genre catalog and the
 * popular rails — each optional, so the screen stays readable and the failure paths
 * are in one place instead of several injected services inside a composable.
 */
class HomeService(
    private val continueWatchingService: ContinueWatchingService,
    private val tmdbService: TmdbService,
    private val popularService: PopularTmdbService,
    private val genreService: TmdbGenreService,
    private val configurationService: ConfigurationService,
    private val isUnreachable: (Throwable) -> Boolean = { false },
) {
    /** Current UI language, derived from the configuration; the single source of truth. */
    val language: Flow<Language> = configurationService.config
        .map { it.generalConfig.language }
        .distinctUntilChanged()

    /** `true` when the TMDB half is usable; the screen reads it for its rails. */
    fun tmdbAvailable(): Boolean = tmdbService.available

    /** Language currently stored in the configuration. */
    fun currentLanguage(): Language = configurationService.appConfig.generalConfig.language

    /** The continue-watching rail; a failure answers an empty rail, never an error. */
    suspend fun loadContinueWatching(limit: Int = 8): List<ContinueWatchingItem> = continueWatchingService.load(limit)

    /** Genres of [language] for the rails, refreshed in the background when missing. */
    fun loadGenres(language: Language): Map<Int, String> {
        if (!tmdbService.available) return emptyMap()
        val names = genreService.genreNames(language)
        genreService.refreshInBackground()
        return names
    }

    /**
     * The popular rails from the database cache, refreshed at most every three days.
     *
     * The cache is per language, so switching the language clears the previous rails
     * and reloads them. A refresh failure with a stale cache keeps those lists on
     * screen; without one the result tells the holder which error to show.
     */
    suspend fun loadPopular(language: Language): HomePopularResult {
        if (!tmdbService.available) return HomePopularResult.Unavailable
        val outcome = runCatchingCancellable {
            HomePopularResult.Loaded(
                movies = popularService.popular(MediaType.MOVIE, language).map { it.toHomePopularTitle() },
                series = popularService.popular(MediaType.TV, language).map { it.toHomePopularTitle() },
            )
        }
        return outcome.fold(
            onSuccess = { it },
            onFailure = { error ->
                if (isUnreachable(error)) {
                    logger.warn(error) { "tmdb: cannot load the popular rails" }
                    HomePopularResult.Unreachable
                } else {
                    logger.error(error) { "tmdb: popular load failed unexpectedly" }
                    HomePopularResult.Failed
                }
            },
        )
    }
}
