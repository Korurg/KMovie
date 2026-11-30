package com.github.korurg.tmdb

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.database.TmdbRepository
import com.github.korurg.database.domain.GenreRow
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.tmdb.domain.TmdbGenre
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Loads TMDB's genre lists into the database.
 *
 * Genres are the only TMDB data stored for the whole catalog rather than per title:
 * they are language-dependent, small and needed the moment a title's `genre_ids` must
 * be shown as names. Both supported languages are fetched together, so switching the
 * app language does not require a network round trip.
 *
 * The load runs when the integration becomes active — on application start for an
 * already configured install, and right after the key is saved in settings.
 */
class TmdbGenreLoader(
    private val service: TmdbService,
    private val repository: TmdbRepository,
    private val configuration: ConfigurationService,
    private val scope: CoroutineScope,
) {
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Languages that already have genres in the database. */
    fun loadedLanguages(): Set<Language> = Language.ALL
        .filter { repository.genreCount(it) > 0 }
        .toSet()

    /** `true` when every supported language is stored. */
    fun isComplete(): Boolean = loadedLanguages().size == Language.ALL.size

    /** Fire-and-forget load for the application start and the settings screen. */
    fun refreshInBackground(force: Boolean = false) {
        if (!service.available) return
        if (!force && isComplete()) return
        if (_loading.value) return
        scope.launch { refresh(force) }
    }

    /**
     * Fetches every language that is missing (or all of them with [force]) and stores
     * them. Returns `true` when each language ended up stored.
     */
    suspend fun refresh(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        if (!service.available) return@withContext false
        _loading.value = true
        _error.value = null
        try {
            for (language in Language.ALL) {
                if (!force && repository.genreCount(language) > 0) continue
                val rows = runCatching { service.genreNamesByMedia(language) }
                    .onFailure { logger.warn(it) { "tmdb: cannot load ${language.storageCode} genres" } }
                    .getOrNull() ?: continue
                repository.replaceGenres(language, rows.toGenreRows())
            }
            val complete = isComplete()
            if (!complete) _error.value = "tmdbGenresFailed"
            complete
        } finally {
            _loading.value = false
        }
    }

    /** Stored genre names of [language], keyed by TMDB genre id. */
    fun genreNames(language: Language): Map<Int, String> {
        val direct = repository.genres(language)
        if (direct.isNotEmpty()) return direct
        return repository.genres(Language.FALLBACK)
    }

    /** The genre catalog stored for [language], for a settings/status line. */
    fun storedCount(language: Language): Int = repository.genreCount(language)
}

private fun Map<MediaType, List<TmdbGenre>>.toGenreRows(): List<GenreRow> =
    flatMap { (media, genres) ->
        genres.map { GenreRow(genreId = it.id, name = it.name, media = media) }
    }
