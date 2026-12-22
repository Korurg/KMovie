package com.github.korurg.feature.tmdb

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.tmdb.domain.TmdbCheckResult
import com.github.korurg.feature.tmdb.domain.TmdbPosterCacheLimits
import com.github.korurg.feature.tmdb.domain.TmdbSettingsValues
import com.github.korurg.feature.tmdb.domain.TmdbStatus
import com.github.korurg.feature.tmdb.posters.PosterCacheStats
import com.github.korurg.feature.tmdb.posters.TmdbPosterCache
import com.github.korurg.shared.language.Language
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The scenario of the TMDB settings screen: reading and saving the section, checking the
 * connection with a genre reload, and managing the genre and poster caches.
 */
class TmdbSettingsService(
    private val configuration: ConfigurationService,
    private val tmdb: TmdbService,
    private val genreService: TmdbGenreService,
    private val cache: TmdbPosterCache,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Current editable settings values. */
    fun values(): TmdbSettingsValues {
        val config = configuration.appConfig.tmdbConfig
        return TmdbSettingsValues(
            enabled = config.enabled,
            apiKey = config.apiKey,
            cacheLimitBytes = config.posterCacheLimitBytes,
        )
    }

    /** Last connection check of a configured integration, `Unknown` otherwise. */
    fun status(): TmdbStatus =
        if (configuration.appConfig.tmdbConfig.configured) tmdb.status.value else TmdbStatus.Unknown

    suspend fun stats(): PosterCacheStats = withContext(ioDispatcher) { cache.stats() }

    suspend fun clearCache(): PosterCacheStats = withContext(ioDispatcher) { cache.clear() }

    suspend fun loadedLanguages(): Set<Language> = withContext(ioDispatcher) { genreService.loadedLanguages() }

    fun updateEnabled(enabled: Boolean): Result<Unit> = configuration.updateSection { current ->
        current.copy(tmdbConfig = current.tmdbConfig.copy(enabled = enabled))
    }

    fun updateApiKey(apiKey: String): Result<Unit> = configuration.updateSection { current ->
        current.copy(tmdbConfig = current.tmdbConfig.copy(apiKey = apiKey.trim()))
    }

    fun updateCacheLimit(bytes: Long): Result<Unit> {
        if (!TmdbPosterCacheLimits.isValid(bytes)) return Result.success(Unit)
        return configuration.updateSection { current ->
            current.copy(tmdbConfig = current.tmdbConfig.copy(posterCacheLimitBytes = bytes))
        }
    }

    /** Checks the connection and, when the key works, loads the genres right away. */
    suspend fun checkConnection(): TmdbCheckResult {
        val status = tmdb.checkConnection()
        val genresLoaded = if (status == TmdbStatus.Ok) genreService.refresh() else true
        return TmdbCheckResult(status, genresLoaded)
    }

    /** Forces a reload of both genre lists. */
    suspend fun reloadGenres(): Boolean = genreService.refresh(force = true)
}
