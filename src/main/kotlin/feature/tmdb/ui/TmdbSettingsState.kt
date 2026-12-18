package com.github.korurg.feature.tmdb.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.TmdbConfig
import com.github.korurg.feature.tmdb.TmdbGenreLoader
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.domain.TmdbStatus
import com.github.korurg.feature.tmdb.posters.PosterCacheStats
import com.github.korurg.feature.tmdb.posters.TmdbPosterCache
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.language.Language
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val logger = KotlinLogging.logger {}

private const val MIB = 1024.0 * 1024.0
private const val CACHE_LIMIT_DIGITS = 6

internal fun formatMib(bytes: Long): String = String.format(Locale.ROOT, "%.0f", bytes / MIB)

internal fun parseMib(text: String): Long? =
    text.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { (it * MIB).toLong() }

/** Hoisted state and actions of the TMDB settings screen. */
class TmdbSettingsState(
    private val configurationService: ConfigurationService,
    private val service: TmdbService,
    private val cache: TmdbPosterCache,
    private val genreLoader: TmdbGenreLoader,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val saved = configurationService.appConfig.tmdbConfig

    /** Whether enabled. */
    var enabled by mutableStateOf(saved.enabled)

    /** API key. */
    var apiKey by mutableStateOf(saved.apiKey)

    /** Cache limit. */
    var cacheLimit by mutableStateOf(formatMib(saved.posterCacheLimitBytes))

    /** Status. */
    var status by mutableStateOf<TmdbStatus>(TmdbStatus.Unknown)

    /** Whether checking. */
    var checking by mutableStateOf(false)

    /** Whether loading. */
    var loading by mutableStateOf(false)

    /** Stats. */
    var stats by mutableStateOf<PosterCacheStats?>(null)

    /** Message key. */
    var messageKey by mutableStateOf<String?>(null)

    /** Message is error. */
    var messageIsError by mutableStateOf(false)

    // Bumped after a genre reload so the "loaded languages" line re-reads the DB.

    /** Genre refresh. */
    var genreRefresh by mutableStateOf(0)

    /** Whether limit valid. */
    val limitValid: Boolean
        get() {
            val limitBytes = parseMib(cacheLimit) ?: return false
            return limitBytes in TmdbConfig.MIN_POSTER_CACHE_LIMIT_BYTES..TmdbConfig.MAX_POSTER_CACHE_LIMIT_BYTES
        }

    suspend fun loadInitial() {
        stats = withContext(ioDispatcher) { cache.stats() }
        if (saved.configured) status = service.status.value
    }

    fun updateEnabled(value: Boolean) {
        enabled = value
        persist(current().copy(enabled = value))
        if (value) check()
    }

    fun updateApiKey(value: String) {
        apiKey = value.trim()
        persist(current().copy(apiKey = apiKey))
    }

    fun updateCacheLimit(text: String) {
        cacheLimit = text.filter(Char::isDigit).take(CACHE_LIMIT_DIGITS)
        persistLimit()
    }

    fun check() {
        scope.launch {
            checking = true
            messageKey = null
            try {
                // The key might have been typed a moment ago; the save is immediate, so
                // the check reads what is stored now.
                val result = runCatchingCancellable { service.checkConnection() }
                    .onFailure { logger.error(it) { "tmdb: connection check failed unexpectedly" } }
                    .getOrNull()
                if (result != null) {
                    status = result
                    // A working integration loads the genre catalog right away, so the
                    // search screen can name genres without waiting for a restart.
                    if (result == TmdbStatus.Ok) {
                        val loaded = runCatchingCancellable { genreLoader.refresh() }
                            .onFailure { logger.error(it) { "tmdb: genre refresh failed unexpectedly" } }
                            .getOrDefault(false)
                        messageKey = if (loaded) null else "tmdbGenresFailed"
                        messageIsError = !loaded
                    }
                }
            } finally {
                checking = false
            }
        }
    }

    fun reloadGenres() {
        scope.launch {
            loading = true
            try {
                val ok = runCatchingCancellable { genreLoader.refresh(force = true) }
                    .onFailure { logger.error(it) { "tmdb: genre refresh failed unexpectedly" } }
                    .getOrDefault(false)
                messageKey = if (ok) null else "tmdbGenresFailed"
                messageIsError = !ok
                // The count comes from the database and changed just now.
                genreRefresh++
            } finally {
                loading = false
            }
        }
    }

    fun clearCache() {
        scope.launch {
            runCatchingCancellable { withContext(ioDispatcher) { cache.clear() } }
                .onSuccess { cleared ->
                    stats = cleared
                    messageKey = "tmdbPosterCacheCleared"
                    messageIsError = false
                }
                .onFailure { logger.error(it) { "tmdb: cannot clear the poster cache" } }
        }
    }

    fun loadedLanguages(): Set<Language> = genreLoader.loadedLanguages()

    /** Current stored section: the local `saved` snapshot goes stale after each save. */
    private fun current(): TmdbConfig = configurationService.appConfig.tmdbConfig

    private fun persist(next: TmdbConfig) {
        configurationService.save(appConfig = configurationService.appConfig.copy(tmdbConfig = next))
    }

    /** Keeps the saved limit in step with the field while it stays valid. */
    private fun persistLimit() {
        val bytes = parseMib(cacheLimit) ?: return
        if (bytes in TmdbConfig.MIN_POSTER_CACHE_LIMIT_BYTES..TmdbConfig.MAX_POSTER_CACHE_LIMIT_BYTES) {
            persist(current().copy(posterCacheLimitBytes = bytes))
        }
    }
}
