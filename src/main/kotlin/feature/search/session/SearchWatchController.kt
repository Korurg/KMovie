package com.github.korurg.feature.search.session

import com.github.korurg.feature.search.SearchScreenService
import com.github.korurg.feature.search.domain.SearchAudioEvent
import com.github.korurg.feature.search.domain.SearchRelease
import com.github.korurg.feature.search.domain.SearchWatchOutcome
import com.github.korurg.feature.search.ui.SearchAudioPickerUiState
import com.github.korurg.feature.search.ui.SearchUiState
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.i18n.MessageKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Watch and audio-picker actions behind the search state holder. */
internal class SearchWatchController(
    private val state: MutableStateFlow<SearchUiState>,
    private val service: SearchScreenService,
    private val pipeline: SearchPipeline,
    private val scope: CoroutineScope,
) {
    private var currentAudioResult: SearchRelease? = null
    private var pendingAudioChoice: CompletableDeferred<AudioOption?>? = null

    /** Watches [result], asking for a dubbing choice through the picker when needed. */
    fun onWatch(result: SearchRelease) {
        if (result.torrentLink == null) return
        currentAudioResult = result
        scope.launch {
            val outcome = service.watch(result) { options -> awaitAudioPick(options) }
            val message = when (outcome) {
                SearchWatchOutcome.Watching -> MessageKey.WATCHING

                is SearchWatchOutcome.Failed ->
                    MessageKey.of(outcome.messageKey) ?: MessageKey.TORRENT_ADD_FAILED
            }
            state.update { it.copy(notice = message) }
        }
    }

    /** Handles every dubbing picker action. */
    fun onAudioEvent(event: SearchAudioEvent) {
        when (event) {
            is SearchAudioEvent.Picked -> answerAudioPick(event.option)
            SearchAudioEvent.Dismissed -> answerAudioPick(null)
            is SearchAudioEvent.Rated -> rateAudio(event.option, event.rating)
        }
    }

    private fun rateAudio(option: AudioOption, rating: Int) {
        scope.launch {
            service.rateAudio(option, rating)
            val result = currentAudioResult ?: return@launch
            val updated = service.audioOptions(result)
            state.update { current ->
                val picker = current.audioPicker
                current.copy(
                    audioPicker = picker?.copy(options = updated),
                    rankingRevision = current.rankingRevision + 1,
                )
            }
            pipeline.onRankingChanged()
        }
    }

    private suspend fun awaitAudioPick(options: List<AudioOption>): AudioOption? {
        pendingAudioChoice?.let { previous ->
            pendingAudioChoice = null
            previous.complete(null)
        }
        val answer = CompletableDeferred<AudioOption?>()
        pendingAudioChoice = answer
        state.update { it.copy(audioPicker = SearchAudioPickerUiState(options)) }
        return try {
            answer.await()
        } finally {
            if (pendingAudioChoice === answer) {
                pendingAudioChoice = null
                state.update { it.copy(audioPicker = null) }
            }
        }
    }

    private fun answerAudioPick(option: AudioOption?) {
        val pending = pendingAudioChoice ?: return
        pendingAudioChoice = null
        state.update { it.copy(audioPicker = null) }
        pending.complete(option)
    }
}
