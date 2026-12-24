package com.github.korurg.feature.title.session

import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.domain.matchesTorrentHash
import com.github.korurg.feature.title.ui.TitleStateHolder
import com.github.korurg.feature.title.ui.mapper.toMessageKey
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.release.SearchResult
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

internal fun TitleStateHolder.playEpisodeFile(episode: TitleEpisodeRow) {
    val snapshot = mutableState.value
    val generation = loadGeneration
    audioReleaseKey = episode.torrentHash?.let { hash ->
        snapshot.response.items.firstOrNull { it.matchesTorrentHash(hash) }?.key
    }
    val titleId = snapshot.storedTitleId
    scope.launch {
        val pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult? = { request ->
            audioChoice.await(request)
        }
        val outcome = runCatchingCancellable {
            releaseScenario.playEpisode(titleId, episode, pickAudio)
        }.onFailure { logger.error(it) { "title: cannot play the episode" } }
            .getOrNull()
        finishWatch(outcome, generation)
    }
}

internal fun TitleStateHolder.playEpisodeRelease(episode: TitleEpisodeRow, release: SearchResult) {
    val snapshot = mutableState.value
    val generation = loadGeneration
    audioReleaseKey = release.key
    scope.launch {
        val pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult? = { request ->
            audioChoice.await(request)
        }
        val outcome = runCatchingCancellable {
            releaseScenario.watchEpisode(
                releaseKey = release.key,
                titleId = snapshot.storedTitleId,
                episode = episode.ref,
                pickAudio = pickAudio,
                seasonNumber = episode.ref.season,
            )
        }.onFailure { logger.error(it) { "title: cannot watch the episode release" } }
            .getOrNull()
        finishWatch(outcome, generation)
    }
}

internal suspend fun TitleStateHolder.finishWatch(outcome: TitleWatchOutcome?, generation: Int) {
    if (generation != loadGeneration) return
    val notice = when (outcome) {
        is TitleWatchOutcome.Watching -> MessageKey.WATCHING
        is TitleWatchOutcome.Failed -> outcome.reason.toMessageKey()
        null -> MessageKey.TORRENT_ADD_FAILED
    }
    mutableState.update { it.copy(notice = notice) }
    reloadBlocks(false)
}
