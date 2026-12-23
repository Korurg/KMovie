package com.github.korurg.feature.taste.ui

import com.github.korurg.feature.taste.TasteSurveyService
import com.github.korurg.feature.taste.domain.TasteSurveyCard
import com.github.korurg.feature.taste.ui.mapper.toUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

/**
 * State holder of the home taste survey card.
 *
 * Loads the current card when the home screen opens, reloads it on expiry or
 * language change, and saves every rating or statement click immediately. Actions
 * survive navigation; the expiry timer belongs to the screen and is cancelled on
 * leave. Service errors arrive as `null` and hide the card.
 */
class TasteSurveyStateHolder(private val service: TasteSurveyService, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(TasteSurveyUiState())

    /** Current card state. */
    val state: StateFlow<TasteSurveyUiState> = _state.asStateFlow()

    private val mutex = Mutex()
    private val loadGeneration = AtomicLong(0)
    private var screenJob: Job? = null
    private var screenScope: CoroutineScope? = null
    private var expiryJob: Job? = null

    /** Starts loading the card; repeated calls while active are ignored. */
    fun onScreenEntered() {
        if (screenJob?.isActive == true) return
        val job = SupervisorJob(scope.coroutineContext[Job])
        val screen = CoroutineScope(scope.coroutineContext + job)
        screenJob = job
        screenScope = screen
        reload(screen)
    }

    /** Stops the expiry timer and in-flight loads; the last state stays visible. */
    fun onScreenExited() {
        screenScope?.cancel()
        screenScope = null
        screenJob = null
        expiryJob?.cancel()
        expiryJob = null
        loadGeneration.incrementAndGet()
    }

    /** Reloads the card texts after the UI language changed. */
    fun onLanguageChanged() {
        screenScope?.let(::reload)
    }

    /** Saves the chosen rating. */
    fun onRatingSelected(rating: Int) = save { service.saveRating(rating) }

    /** Toggles one offered statement and saves it immediately. */
    fun onStatementToggled(statementId: Long) = save { service.toggleStatement(statementId) }

    private fun reload(screen: CoroutineScope) {
        val generation = loadGeneration.incrementAndGet()
        screen.launch {
            mutex.withLock {
                if (generation != loadGeneration.get()) return@launch
                val card = service.loadCard()
                if (generation != loadGeneration.get()) return@launch
                applyCard(screen, card)
            }
        }
    }

    private fun save(action: suspend () -> TasteSurveyCard?) {
        if (!_state.value.visible) return
        scope.launch {
            mutex.withLock {
                val card = action()
                applyCard(screenScope, card)
            }
        }
    }

    private fun applyCard(screen: CoroutineScope?, card: TasteSurveyCard?) {
        if (card == null) {
            clearCard()
            return
        }
        _state.value = card.toUiState()
        if (screen == null) {
            expiryJob?.cancel()
            expiryJob = null
        } else {
            scheduleExpiry(screen, card.expiresAt)
        }
    }

    private fun clearCard() {
        expiryJob?.cancel()
        expiryJob = null
        _state.value = TasteSurveyUiState()
    }

    private fun scheduleExpiry(screen: CoroutineScope, expiresAt: Long) {
        expiryJob?.cancel()
        val wait = (expiresAt - System.currentTimeMillis()).coerceAtLeast(0L)
        expiryJob = screen.launch {
            if (wait > 0) delay(wait)
            expiryJob = null
            reload(screen)
        }
    }
}
