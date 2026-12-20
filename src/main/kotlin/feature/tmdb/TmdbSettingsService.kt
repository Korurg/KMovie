package com.github.korurg.feature.tmdb

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.TmdbConfig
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

    fun updateEnabled(enabled: Boolean) {
        configuration.persistTmdb(configuration.currentTmdb().copy(enabled = enabled))
    }

    fun updateApiKey(apiKey: String) {
        configuration.persistTmdb(configuration.currentTmdb().copy(apiKey = apiKey.trim()))
    }

    fun updateCacheLimit(bytes: Long) {
        if (!TmdbPosterCacheLimits.isValid(bytes)) return
        configuration.persistTmdb(configuration.currentTmdb().copy(posterCacheLimitBytes = bytes))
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

private fun ConfigurationService.currentTmdb(): TmdbConfig = appConfig.tmdbConfig

private fun ConfigurationService.persistTmdb(next: TmdbConfig) {
    save(appConfig = appConfig.copy(tmdbConfig = next))
}
