package com.github.korurg.feature.home.ui

import com.github.korurg.feature.home.HomeService
import com.github.korurg.feature.home.domain.HomePopularResult
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.language.Language
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

private val logger = KotlinLogging.logger {}
private const val POPULAR_RETRY_DELAY_MS = 5_000L

/**
 * State holder of the home screen.
 *
 * Owns the continue-watching rail, the TMDB genre catalog and the popular rails; the
 * language comes from [HomeService] as a flow so changing it in settings reloads the
 * rails without duplicating the language as state here.
 */
class HomeStateHolder(private val homeService: HomeService, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(HomeUiState(tmdbAvailable = homeService.tmdbAvailable()))

    /** Current state. */
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val popularGeneration = AtomicLong(0)
    private val continueGeneration = AtomicLong(0)
    private val genresGeneration = AtomicLong(0)
    private var screenJob: Job? = null
    private var screenScope: CoroutineScope? = null

    @Volatile
    private var activeLanguage: Language? = null

    /** Starts the screen-scoped loads; repeated calls while active are ignored. */
    fun onScreenEntered() {
        if (screenJob?.isActive == true) return
        val tmdbAvailable = homeService.tmdbAvailable()
        _state.update { it.copy(tmdbAvailable = tmdbAvailable) }
        val job = SupervisorJob(scope.coroutineContext[Job])
        val screen = CoroutineScope(scope.coroutineContext + job)
        screenJob = job
        screenScope = screen
        startContinueWatching(screen)
        screen.launch {
            homeService.language.collect { language ->
                activeLanguage = language
                startGenres(screen, language)
                startPopular(screen, language)
            }
        }
    }

    /** Cancels screen-scoped loads; repeating it is harmless. */
    fun onScreenExited() {
        screenScope?.cancel()
        screenScope = null
        screenJob = null
        activeLanguage = null
        popularGeneration.incrementAndGet()
        continueGeneration.incrementAndGet()
        genresGeneration.incrementAndGet()
        _state.update { it.copy(loadingContinue = false, popularLoading = false) }
    }

    /** Retries the popular rails after an error. */
    fun onPopularRetry() {
        if (!_state.value.tmdbAvailable) return
        val screen = screenScope ?: return
        val language = activeLanguage ?: homeService.currentLanguage()
        startPopular(screen, language)
    }

    private fun startContinueWatching(screen: CoroutineScope) {
        val generation = continueGeneration.incrementAndGet()
        screen.launch {
            _state.update { it.copy(loadingContinue = true) }
            try {
                val items = runCatchingCancellable { homeService.loadContinueWatching() }
                    .onFailure { logger.error(it) { "home: continue watching load failed unexpectedly" } }
                    .getOrDefault(emptyList())
                if (generation == continueGeneration.get()) {
                    _state.update { it.copy(continueWatching = items) }
                }
            } finally {
                if (generation == continueGeneration.get()) {
                    _state.update { it.copy(loadingContinue = false) }
                }
            }
        }
    }

    private fun startGenres(screen: CoroutineScope, language: Language) {
        val generation = genresGeneration.incrementAndGet()
        if (!_state.value.tmdbAvailable) {
            _state.update { it.copy(genreNames = emptyMap()) }
            return
        }
        screen.launch {
            val names = runCatchingCancellable { homeService.loadGenres(language) }
                .onFailure { logger.error(it) { "home: genre load failed unexpectedly" } }
                .getOrDefault(emptyMap())
            if (generation == genresGeneration.get() && currentCoroutineContext().isActive) {
                _state.update { it.copy(genreNames = names) }
            }
        }
    }

    /**
     * Loads the popular rails and, on a transient TMDB outage, retries every five
     * seconds while the screen is open. A stale language's load never overwrites the
     * newer one because every update checks the generation.
     */
    private fun startPopular(screen: CoroutineScope, language: Language) {
        if (!_state.value.tmdbAvailable) return
        val generation = popularGeneration.incrementAndGet()
        screen.launch {
            while (currentCoroutineContext().isActive) {
                if (generation != popularGeneration.get()) return@launch
                _state.update { it.copy(popularLoading = true) }
                var retry = false
                try {
                    val outcome = runCatchingCancellable {
                        if (_state.value.popularLanguage != language) {
                            // A failed switch must not leave the previous language's rails on screen.
                            _state.update { it.copy(popularMovies = emptyList(), popularSeries = emptyList()) }
                        }
                        homeService.loadPopular(language)
                    }.onFailure { logger.error(it) { "home: popular load failed unexpectedly" } }
                    if (generation != popularGeneration.get()) return@launch
                    when (val result = outcome.getOrDefault(HomePopularResult.Failed)) {
                        is HomePopularResult.Loaded -> _state.update {
                            it.copy(
                                popularMovies = result.movies,
                                popularSeries = result.series,
                                popularLanguage = language,
                                // Kept on failure until the retry succeeds: the error stays readable while
                                // the background retry is in flight instead of flickering away.
                                popularError = null,
                            )
                        }

                        HomePopularResult.Unreachable -> {
                            _state.update { it.copy(popularError = MessageKey.TMDB_UNREACHABLE) }
                            retry = true
                        }

                        HomePopularResult.Failed -> {
                            _state.update { it.copy(popularError = MessageKey.TMDB_POPULAR_FAILED) }
                        }

                        HomePopularResult.Unavailable -> Unit
                    }
                } finally {
                    if (generation == popularGeneration.get()) {
                        _state.update { it.copy(popularLoading = false) }
                    }
                }
                if (!retry || generation != popularGeneration.get()) return@launch
                delay(POPULAR_RETRY_DELAY_MS)
                if (generation != popularGeneration.get()) return@launch
            }
        }
    }
}
