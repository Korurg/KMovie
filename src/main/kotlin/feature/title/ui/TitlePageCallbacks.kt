package com.github.korurg.feature.title.ui

import com.github.korurg.feature.audio.ui.AudioPicker
import com.github.korurg.feature.episodes.domain.EpisodeRow
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.playback.domain.PlaybackRequest
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

/** Turns title page events into state changes and service calls. */
class TitlePageCallbacks(
    private val state: TitlePageState,
    private val scope: CoroutineScope,
    private val audioPicker: AudioPicker,
    private val cardServices: TitleCardServices,
    private val playServices: TitlePlayServices,
    private val onBack: () -> Unit,
) {
    /** Current audio result. */
    var currentAudioResult: SearchResult? = null

    fun buildActions(): TitleDetailsActions = TitleDetailsActions(
        onSeasonSelected = ::onSeasonSelected,
        onPlayEpisode = ::playEpisode,
        onFilterChange = ::onFilterChange,
        onWatch = ::watch,
        onResumeFile = ::resumeFile,
        onBack = ::back,
        onRefresh = ::refresh,
        onNoticeDismiss = ::dismissNotice,
    )

    /** Plays one episode: the mapped file of the torrent it belongs to. */
    private fun playEpisode(row: EpisodeRow) {
        val hash = row.torrentHash ?: return
        val path = row.filePath ?: return
        // The mapping is the authority on the file; the index is only a hint, but it
        // saves a status round trip when it is known.
        scope.launch {
            val file = if (row.fileIndex > 0) {
                TorrentFile(row.fileIndex, path)
            } else {
                runCatchingCancellable {
                    cardServices.torrServer.status(hash)?.files?.firstOrNull { it.path == path }
                }.onFailure { error ->
                    if (error is TorrServerUnavailableException) {
                        logger.debug(error) { "torrserver: cannot resolve the episode file" }
                    } else {
                        logger.error(error) { "torrserver: cannot resolve the episode file" }
                    }
                }.getOrNull() ?: TorrentFile(0, path)
            }
            playServices.playService.play(
                PlaybackRequest(
                    torrentHash = hash,
                    filePath = path,
                    fileIndex = file.id,
                    fallbackFile = file,
                    titleId = state.storedTitleId,
                    restartFromBeginning = row.progress?.watchedToEnd == true,
                ),
            )
        }
    }

    private fun resumeFile() {
        val resume = state.card?.resumeFile ?: return
        playServices.playService.play(
            PlaybackRequest(
                torrentHash = resume.torrentHash,
                filePath = resume.filePath,
                fileIndex = state.resumeFileIndex,
                fallbackFile = TorrentFile(state.resumeFileIndex, resume.filePath),
                titleId = state.storedTitleId,
            ),
        )
    }

    private fun watch(result: SearchResult) {
        currentAudioResult = result
        scope.launch {
            state.notice = playServices.watchRelease.watch(
                result = result,
                titleId = state.storedTitleId,
                // A series continues at its next episode: the release may be a whole
                // season pack, and its largest file is not where watching starts.
                continued = state.episodes.upNext?.ref ?: state.episodes.continueWatching?.ref,
                pickAudio = { options -> audioPicker.pick(options) },
            )
            // The release just watched is now part of the title: reload so the
            // list, the torrent block and the episode block include it without
            // reopening the card.
            reloadTitle(state, cardServices, includeResumeFile = false)
        }
    }

    private fun onSeasonSelected(season: Int) {
        state.selectedSeason = season
        state.seasonListPinned = true
    }

    private fun onFilterChange(filters: ReleaseFilters) {
        state.category = filters.category
        state.voice = filters.voice
        state.quality = filters.quality
        if (filters.season != state.season) {
            state.seasonFilterPinned = true
        }
        state.season = filters.season
        state.sort = filters.sort
        state.descending = filters.descending
    }

    private fun back() {
        state.reset()
        onBack()
    }

    private fun refresh() {
        state.refreshGeneration++
    }

    private fun dismissNotice() {
        state.notice = null
    }
}
