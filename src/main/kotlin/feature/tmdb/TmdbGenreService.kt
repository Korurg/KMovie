package com.github.korurg.feature.tmdb

import com.github.korurg.database.GenreRepository
import com.github.korurg.database.domain.tmdb.GenreRow
import com.github.korurg.feature.tmdb.domain.TmdbGenre
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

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
class TmdbGenreService(
    private val service: TmdbService,
    private val repository: GenreRepository,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Guards the background entry point so two screens cannot start two loads. */
    private val refreshStarted = AtomicBoolean(false)

    private val _loading = MutableStateFlow(false)

    /** Whether loading. */
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)

    /** Current error. */
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Languages that already have genres in the database. */
    fun loadedLanguages(): Set<Language> = Language.ALL
        .filter { language ->
            runCatching { repository.genreCount(language) }
                .onFailure { logger.error(it) { "database: cannot count genres for ${language.storageCode}" } }
                .getOrDefault(0) > 0
        }
        .toSet()

    /** `true` when every supported language is stored. */
    fun isComplete(): Boolean = loadedLanguages().size == Language.ALL.size

    /** Fire-and-forget load for the application start and the settings screen. */
    fun refreshInBackground(force: Boolean = false) {
        if (!service.available) return
        if (!force && isComplete()) return
        // Check-and-set in one step: `_loading` is set inside `refresh`, so two callers
        // between the check and the launch used to both start a load.
        if (!refreshStarted.compareAndSet(false, true)) return
        scope.launch {
            try {
                refresh(force)
            } finally {
                refreshStarted.set(false)
            }
        }
    }

    /**
     * Fetches every language that is missing (or all of them with [force]) and stores
     * them. Returns `true` when each language ended up stored.
     */
    suspend fun refresh(force: Boolean = false): Boolean = withContext(ioDispatcher) {
        if (!service.available) return@withContext false
        _loading.value = true
        _error.value = null
        logger.debug { "tmdb: refreshing genres (force=$force)" }
        try {
            for (language in Language.ALL) {
                val stored = runCatching { repository.genreCount(language) }
                    .onFailure { logger.error(it) { "database: cannot count genres for ${language.storageCode}" } }
                    .getOrDefault(0)
                if (force || stored == 0) {
                    val rows = runCatchingCancellable { service.genreNamesByMedia(language) }
                        .onFailure { logger.warn(it) { "tmdb: cannot load ${language.storageCode} genres" } }
                        .getOrNull()
                    if (rows != null) {
                        logger.debug {
                            "tmdb: loaded ${rows.values.sumOf { it.size }} genres for ${language.storageCode}"
                        }
                        runCatching { repository.replaceGenres(language, rows.toGenreRows()) }
                            .onFailure {
                                logger.error(it) { "database: cannot save genres for ${language.storageCode}" }
                            }
                    }
                }
            }
            val complete = isComplete()
            if (complete) {
                logger.info { "tmdb: genre catalog is complete" }
            } else {
                _error.value = "tmdbGenresFailed"
                logger.debug { "tmdb: genre catalog is still incomplete" }
            }
            complete
        } finally {
            _loading.value = false
        }
    }

    /** Stored genre names of [language], keyed by TMDB genre id. */
    fun genreNames(language: Language): Map<Int, String> {
        val direct = readGenres(language)
        if (direct.isNotEmpty()) return direct
        return readGenres(Language.FALLBACK)
    }

    private fun readGenres(language: Language): Map<Int, String> = runCatching { repository.genres(language) }
        .onFailure { logger.error(it) { "database: cannot read genres for ${language.storageCode}" } }
        .getOrDefault(emptyMap())
}

private fun Map<MediaType, List<TmdbGenre>>.toGenreRows(): List<GenreRow> = flatMap { (media, genres) ->
    genres.map { GenreRow(genreId = it.id, name = it.name, media = media) }
}
