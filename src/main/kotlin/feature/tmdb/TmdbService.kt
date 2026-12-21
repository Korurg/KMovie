package com.github.korurg.feature.tmdb

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.tmdb.api.TmdbProbe
import com.github.korurg.feature.tmdb.client.TmdbClient
import com.github.korurg.feature.tmdb.domain.TmdbEpisode
import com.github.korurg.feature.tmdb.domain.TmdbGenre
import com.github.korurg.feature.tmdb.domain.TmdbStatus
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.feature.tmdb.exception.TmdbAuthException
import com.github.korurg.feature.tmdb.mapper.toDetails
import com.github.korurg.feature.tmdb.mapper.toTitle
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private val logger = KotlinLogging.logger {}

/**
 * Direct access to TMDB: search, popular lists, details, genres and the connection
 * check. Everything crosses the boundary as app models and shared enums; the wire
 * DTOs stay inside [com.github.korurg.feature.tmdb.api].
 *
 * The API key and language are read on every call instead of being captured at
 * construction: the settings screen writes the key into [ConfigurationService] while
 * the app runs, and a key typed a second ago must work without a restart.
 */
class TmdbService(
    private val client: TmdbClient,
    private val configuration: ConfigurationService,
    private val languageProvider: () -> Language,
) {
    private val _status = MutableStateFlow<TmdbStatus>(TmdbStatus.Unknown)

    /** Last connection check; `Unknown` until [checkConnection] runs. */
    val status: StateFlow<TmdbStatus> = _status.asStateFlow()

    /** Whether the integration is switched on and has a key. */
    val available: Boolean get() = configuration.appConfig.tmdbConfig.configured

    /**
     * Checks whether TMDB can be reached and the key is accepted.
     *
     * The three outcomes are kept apart on purpose: a wrong key is not a blocked
     * network, and the settings screen says which one it is.
     */
    suspend fun checkConnection(): TmdbStatus {
        if (!available) {
            logger.debug { "tmdb: connection check skipped, the integration is not configured" }
            _status.value = TmdbStatus.Unknown
            return TmdbStatus.Unknown
        }
        _status.value = TmdbStatus.Checking
        val result = when (val probe = client.probe(apiKey())) {
            TmdbProbe.Connected -> {
                logger.info { "tmdb: connection check succeeded" }
                TmdbStatus.Ok
            }

            TmdbProbe.Unauthorized -> {
                logger.warn { "tmdb: connection check failed: the key was rejected" }
                TmdbStatus.Unauthorized
            }

            is TmdbProbe.Unreachable -> {
                logger.warn { "tmdb: connection check failed: ${probe.detail.orEmpty()}" }
                TmdbStatus.Unreachable(probe.detail)
            }
        }
        _status.value = result
        return result
    }

    suspend fun search(query: String, page: Int = 1): List<TmdbTitle> {
        requireConfigured()
        return client.search(apiKey(), query.trim(), language().localeTag, page)
            .results
            // `search/multi` also returns people; they have no release to look for.
            .filter { MediaType.of(it.mediaType) != null }
            .mapNotNull { it.toTitle() }
    }

    suspend fun popular(type: MediaType, page: Int = 1, language: Language = this.language()): List<TmdbTitle> {
        requireConfigured()
        return client.popular(apiKey(), type.apiValue, language.localeTag, page)
            .results
            .mapNotNull { it.toTitle(type) }
    }

    suspend fun details(type: MediaType, id: TmdbId, language: Language = languageProvider()): TmdbTitleDetails {
        requireConfigured()
        return client.details(apiKey(), type.apiValue, id.value, language.localeTag).toDetails(type)
    }

    /**
     * Episodes of one season, with their names.
     *
     * Only a series has them: asking a film for a season is a programming error, so
     * [TmdbTitleDetails.type] is checked by the caller. A season TMDB does not know
     * yet (unaired) answers an empty list rather than failing the whole card.
     */
    suspend fun episodes(type: MediaType, id: TmdbId, seasonNumber: Int): List<TmdbEpisode> {
        if (type != MediaType.TV) return emptyList()
        requireConfigured()
        return client.season(apiKey(), id.value, seasonNumber, language().localeTag)
            .episodes
            .map { episode ->
                TmdbEpisode(
                    seasonNumber = episode.seasonNumber.takeIf { it > 0 } ?: seasonNumber,
                    episodeNumber = episode.episodeNumber,
                    name = episode.name?.takeIf { it.isNotBlank() },
                    overview = episode.overview?.takeIf { it.isNotBlank() },
                    airDate = episode.airDate?.takeIf { it.isNotBlank() },
                    runtimeMinutes = episode.runtime?.takeIf { it > 0 },
                    stillPath = episode.stillPath?.takeIf { it.isNotBlank() },
                )
            }
            .filter { it.episodeNumber > 0 }
    }

    /** Genre names of one media type for [language], as TMDB returns them. */
    suspend fun genres(type: MediaType, language: Language = this.language()): List<TmdbGenre> {
        requireConfigured()
        return client.genres(apiKey(), type.apiValue, language.localeTag).map { TmdbGenre(it.id, it.name) }
    }

    /** Film and series genres of [language] merged into one id -> name map. */
    suspend fun genreNames(language: Language): Map<Int, String> =
        genreNamesByMedia(language).values.flatten().associate { it.id to it.name }

    /** Genres of [language] split by media type: the genre table stores both lists. */
    suspend fun genreNamesByMedia(language: Language): Map<MediaType, List<TmdbGenre>> =
        MediaType.entries.associateWith { type -> genres(type, language) }

    /** The API sometimes returns `null` strings, so blanks are filtered here once. */
    private fun apiKey(): String = configuration.appConfig.tmdbConfig.apiKey.trim()

    private fun language(): Language = languageProvider()

    private fun requireConfigured() {
        if (!available) throw TmdbAuthException()
    }
}
