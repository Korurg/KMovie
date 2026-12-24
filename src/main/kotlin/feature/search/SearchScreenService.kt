package com.github.korurg.feature.search

import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.WatchReleaseService
import com.github.korurg.feature.recommendation.ReleaseRecommenderService
import com.github.korurg.feature.search.domain.SearchFailure
import com.github.korurg.feature.search.domain.SearchRequest
import com.github.korurg.feature.search.domain.SearchSearchOutcome
import com.github.korurg.feature.search.domain.SearchSuggestionsOutcome
import com.github.korurg.feature.search.domain.SearchWatchFailure
import com.github.korurg.feature.search.domain.SearchWatchOutcome
import com.github.korurg.feature.search.mapper.toJackettFilters
import com.github.korurg.feature.search.mapper.toJackettSearchFailure
import com.github.korurg.feature.search.mapper.toJackettSort
import com.github.korurg.feature.search.mapper.toReleaseSort
import com.github.korurg.feature.search.mapper.toSearchResponse
import com.github.korurg.feature.search.mapper.toSearchSuggestion
import com.github.korurg.feature.search.mapper.toSearchWatchOutcome
import com.github.korurg.feature.search.mapper.toTmdbSearchFailure
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.ranking.RecommendationProfile
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.window.MonitorSize
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * The search screen's data pipelines: Jackett search and ranking, TMDB
 * suggestions and genres, and the watch/audio scenarios.
 */
class SearchScreenService(
    private val sources: SearchSourcesService,
    private val watchRelease: WatchReleaseService,
    private val audio: AudioService,
    private val libraryAdd: LibraryAddService,
    private val recommender: ReleaseRecommenderService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Whether the TMDB half of the screen is usable. */
    val tmdbAvailable: Boolean get() = sources.tmdbAvailable

    /** Keys of results that are being added to the library right now. */
    val inProgress: StateFlow<Set<String>> get() = libraryAdd.inProgress

    /** Runs one Jackett search and ranks the returned page with [request.profile]. */
    suspend fun search(request: SearchRequest): SearchSearchOutcome {
        logger.debug { "jackett: search started for \"${request.query}\"" }
        val outcome = runCatchingCancellable {
            sources.searchService.search(
                query = request.query,
                filters = request.filters.toJackettFilters(),
                sort = request.sort.toJackettSort(),
                descending = request.descending,
                generation = request.generation,
            )
        }
        return outcome.fold(
            onSuccess = { response ->
                logger.debug { "jackett: search returned ${response.items.size} results" }
                val domain = response.toSearchResponse()
                if (request.profile != null) {
                    val ranked = recommender.rank(
                        domain.items,
                        request.sort.toReleaseSort(),
                        request.descending,
                        request.profile,
                    )
                    SearchSearchOutcome.Success(
                        response = domain.copy(items = ranked.ordered),
                        evaluations = ranked.evaluations,
                        bestKey = ranked.bestKey,
                    )
                } else {
                    SearchSearchOutcome.Success(domain, emptyMap(), null)
                }
            },
            onFailure = { error ->
                val failure = error.toJackettSearchFailure()
                when (failure) {
                    SearchFailure.NOT_CONFIGURED -> logger.warn(error) { "jackett: search is not configured" }

                    SearchFailure.UNAVAILABLE ->
                        logger.warn(error) { "jackett: no connection is available for the search" }

                    else -> logger.error(error) { "jackett: search failed unexpectedly" }
                }
                SearchSearchOutcome.Failed(failure)
            },
        )
    }

    /** Loads TMDB suggestions for [query]. */
    suspend fun loadSuggestions(query: String): SearchSuggestionsOutcome {
        val tmdb = sources.tmdbService ?: return SearchSuggestionsOutcome.Success(emptyList())
        if (!tmdbAvailable) return SearchSuggestionsOutcome.Success(emptyList())
        logger.debug { "tmdb: loading suggestions for \"$query\"" }
        val outcome = runCatchingCancellable { tmdb.search(query) }
        return outcome.fold(
            onSuccess = { titles ->
                logger.debug { "tmdb: suggestions returned ${titles.size} titles" }
                SearchSuggestionsOutcome.Success(titles.map { it.toSearchSuggestion() })
            },
            onFailure = { error ->
                val failure = error.toTmdbSearchFailure()
                if (failure == SearchFailure.UNREACHABLE) {
                    logger.warn(error) { "tmdb: cannot load suggestions" }
                } else {
                    logger.error(error) { "tmdb: suggestion search failed unexpectedly" }
                }
                SearchSuggestionsOutcome.Failed(failure)
            },
        )
    }

    /** Builds the ranking profile from live settings and audio ratings. */
    suspend fun rankingProfile(
        monitorSize: MonitorSize? = null,
        targetSeason: Int? = null,
        titleId: Long? = null,
    ): RecommendationProfile = recommender.profile(monitorSize, targetSeason, titleId)

    /** Loads genre names of the current UI language. */
    suspend fun genreNames(): Map<Int, String> = withContext(ioDispatcher) {
        runCatchingCancellable { sources.tmdbGenreService?.genreNames(sources.languageProvider()).orEmpty() }
            .onFailure { logger.error(it) { "tmdb: cannot read genres" } }
            .getOrDefault(emptyMap())
    }

    /** Starts a background genre refresh when the integration is configured. */
    fun refreshGenresInBackground() {
        if (tmdbAvailable) sources.tmdbGenreService?.refreshInBackground()
    }

    /** Runs the watch pipeline for [result]. */
    suspend fun watch(
        result: SearchResult,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
    ): SearchWatchOutcome = runCatchingCancellable {
        watchRelease.watch(result, pickAudio = pickAudio).toSearchWatchOutcome()
    }
        .onFailure { logger.error(it) { "library: watch failed unexpectedly" } }
        .getOrElse { SearchWatchOutcome.Failed(SearchWatchFailure.UNEXPECTED) }

    /** Dubbing options of [result]. */
    suspend fun audioOptions(result: SearchResult): List<AudioOption> = withContext(ioDispatcher) {
        runCatchingCancellable { audio.optionsFor(result) }
            .onFailure { logger.error(it) { "audio: cannot read the audio options" } }
            .getOrDefault(emptyList())
    }

    /** Stores the global rating of the studio behind [option]. */
    suspend fun rateAudio(option: AudioOption, rating: Int) {
        withContext(ioDispatcher) {
            runCatchingCancellable { audio.rate(option, rating) }
                .onFailure { logger.error(it) { "audio: cannot save the audio rating" } }
        }
    }
}
