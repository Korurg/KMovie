package com.github.korurg.feature.tmdb.ui

import com.github.korurg.feature.tmdb.TmdbSettingsService
import com.github.korurg.feature.tmdb.domain.TmdbPosterCacheLimits
import com.github.korurg.feature.tmdb.domain.TmdbStatus
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.i18n.MessageKey
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

/** State holder of the TMDB settings screen. */
class TmdbSettingsStateHolder(private val service: TmdbSettingsService, private val scope: CoroutineScope) {
    private var loadJob: Job? = null
    private val _state = MutableStateFlow(initialState())

    /** Current state. */
    val state: StateFlow<TmdbSettingsUiState> = _state.asStateFlow()

    private fun initialState(): TmdbSettingsUiState {
        val values = service.values()
        return TmdbSettingsUiState(
            enabled = values.enabled,
            apiKey = values.apiKey,
            cacheLimit = TmdbPosterCacheLimits.formatMib(values.cacheLimitBytes),
            limitValid = TmdbPosterCacheLimits.isValid(values.cacheLimitBytes),
        )
    }

    /** Reloads the cache stats, loaded genre languages and connection status. */
    fun onScreenEntered() {
        if (loadJob?.isActive == true) return
        loadJob = scope.launch {
            val stats = runCatchingCancellable { service.stats() }
                .onFailure { logger.error(it) { "tmdb: cannot read the poster cache stats" } }
                .getOrNull()
            val languages = runCatchingCancellable { service.loadedLanguages() }
                .onFailure { logger.error(it) { "tmdb: cannot read loaded genre languages" } }
                .getOrNull()
            val status = service.status()
            _state.update { current ->
                current.copy(
                    stats = stats ?: current.stats,
                    loadedLanguages = languages ?: current.loadedLanguages,
                    status = status,
                )
            }
        }
    }

    /** Switches the integration and checks it right away when enabled. */
    fun onEnabledChanged(value: Boolean) {
        _state.update { it.copy(enabled = value) }
        val result = service.updateEnabled(value)
        recordSave(result)
        if (result.isSuccess && value) check()
    }

    /** Saves the typed API key immediately. */
    fun onApiKeyChanged(value: String) {
        val trimmed = value.trim()
        _state.update { it.copy(apiKey = trimmed) }
        recordSave(service.updateApiKey(trimmed))
    }

    /** Saves the cache limit while it stays valid. */
    fun onCacheLimitChanged(value: String) {
        val text = value.filter(Char::isDigit).take(TmdbPosterCacheLimits.CACHE_LIMIT_DIGITS)
        val bytes = TmdbPosterCacheLimits.parseMib(text)
        val valid = bytes != null && TmdbPosterCacheLimits.isValid(bytes)
        _state.update { it.copy(cacheLimit = text, limitValid = valid) }
        if (bytes != null && TmdbPosterCacheLimits.isValid(bytes)) {
            recordSave(service.updateCacheLimit(bytes))
        }
    }

    /** Checks the connection and reloads the genres when the key works. */
    fun onCheckConnection() {
        check()
    }

    private fun check() {
        scope.launch {
            _state.update { it.copy(checking = true, messageKey = null) }
            try {
                val outcome = runCatchingCancellable { service.checkConnection() }
                    .onFailure { logger.error(it) { "tmdb: connection check failed unexpectedly" } }
                    .getOrNull()
                if (outcome != null) {
                    val languages = runCatchingCancellable { service.loadedLanguages() }
                        .onFailure { logger.error(it) { "tmdb: cannot read loaded genre languages" } }
                        .getOrNull()
                    _state.update { current ->
                        val genresFailed = outcome.status == TmdbStatus.Ok && !outcome.genresLoaded
                        current.copy(
                            status = outcome.status,
                            loadedLanguages = languages ?: current.loadedLanguages,
                            messageKey = if (genresFailed) MessageKey.TMDB_GENRES_FAILED else null,
                            messageIsError = genresFailed,
                        )
                    }
                }
            } finally {
                _state.update { it.copy(checking = false) }
            }
        }
    }

    /** Forces a reload of the genre catalog. */
    fun onReloadGenres() {
        scope.launch {
            _state.update { it.copy(loading = true) }
            try {
                val ok = runCatchingCancellable { service.reloadGenres() }
                    .onFailure { logger.error(it) { "tmdb: genre refresh failed unexpectedly" } }
                    .getOrDefault(false)
                val languages = runCatchingCancellable { service.loadedLanguages() }
                    .onFailure { logger.error(it) { "tmdb: cannot read loaded genre languages" } }
                    .getOrNull()
                _state.update { current ->
                    current.copy(
                        messageKey = if (ok) null else MessageKey.TMDB_GENRES_FAILED,
                        messageIsError = !ok,
                        loadedLanguages = languages ?: current.loadedLanguages,
                    )
                }
            } finally {
                _state.update { it.copy(loading = false) }
            }
        }
    }

    /** Empties the poster cache and shows its new stats. */
    fun onClearCache() {
        scope.launch {
            val cleared = runCatchingCancellable { service.clearCache() }
                .onFailure { logger.error(it) { "tmdb: cannot clear the poster cache" } }
                .getOrNull()
            if (cleared != null) {
                _state.update {
                    it.copy(
                        stats = cleared,
                        messageKey = MessageKey.TMDB_POSTER_CACHE_CLEARED,
                        messageIsError = false,
                    )
                }
            }
        }
    }

    private fun recordSave(result: Result<Unit>) {
        if (result.isFailure) {
            _state.update {
                it.copy(messageKey = MessageKey.CONFIG_SAVE_FAILED, messageIsError = true)
            }
        } else {
            _state.update { current ->
                if (current.messageKey == MessageKey.CONFIG_SAVE_FAILED) {
                    current.copy(messageKey = null, messageIsError = false)
                } else {
                    current
                }
            }
        }
    }
}
