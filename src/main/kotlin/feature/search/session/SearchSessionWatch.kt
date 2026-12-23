package com.github.korurg.feature.search.session

import com.github.korurg.feature.search.domain.SearchAudioEvent
import com.github.korurg.feature.search.domain.SearchWatchOutcome
import com.github.korurg.feature.search.ui.SearchStateHolder
import com.github.korurg.feature.search.ui.mapper.toMessageKey
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.release.SearchResult
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun SearchStateHolder.watchResult(result: SearchResult) {
    if (result.torrentLink == null) return
    currentAudioResult = result
    scope.launch {
        val outcome = service.watch(result) { request -> audioChoice.await(request) }
        val message = when (outcome) {
            SearchWatchOutcome.Watching -> MessageKey.WATCHING
            is SearchWatchOutcome.Failed -> outcome.reason.toMessageKey()
        }
        mutableState.update { it.copy(notice = message) }
    }
}

internal fun SearchStateHolder.handleAudioEvent(event: SearchAudioEvent) {
    when (event) {
        is SearchAudioEvent.Picked -> audioChoice.answer(AudioChoiceResult(event.option, event.rememberForSeason))
        SearchAudioEvent.Dismissed -> audioChoice.cancel()
        is SearchAudioEvent.Rated -> rateAudio(event.option, event.rating)
    }
}

private fun SearchStateHolder.rateAudio(option: AudioOption, rating: Int) {
    scope.launch {
        service.rateAudio(option, rating)
        val result = currentAudioResult ?: return@launch
        val updated = service.audioOptions(result)
        mutableState.update { current ->
            val picker = current.audioPicker
            current.copy(
                audioPicker = picker?.copy(request = picker.request.copy(options = updated)),
                rankingRevision = current.rankingRevision + 1,
            )
        }
        onRankingChanged()
    }
}
