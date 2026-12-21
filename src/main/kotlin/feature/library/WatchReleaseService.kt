package com.github.korurg.feature.library

import com.github.korurg.database.TitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.library.domain.AudioStart
import com.github.korurg.feature.library.domain.LibraryResult
import com.github.korurg.feature.library.domain.WatchOutcome
import com.github.korurg.feature.library.domain.WatchReleasePorts
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.episode.pickStart
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.shared.torrent.pickVideo
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * "Watch this release", in one place.
 *
 * The search screen and the title card each had their own copy of this pipeline, and
 * they had already diverged: the card picked a file by the continued episode and looked
 * up the title-wide dubbing preference, the search screen did neither. Here the
 * pipeline is: add to the library → choose the file (the episode for a series) → choose
 * the dubbing (remembered → title-wide → picker) → start the player.
 *
 * Returns a domain outcome; the screen maps its message key to a localized message.
 */
class WatchReleaseService(
    private val library: LibraryService,
    private val titles: TitleRepository,
    private val progress: WatchProgressRepository,
    private val ports: WatchReleasePorts,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * Watches [result].
     *
     * [titleId] is set when the card knows its stored title; the search screen passes
     * none and the release is added as a plain one. [continued] is the episode a series
     * resumes at, which makes the file pick choose the right episode of a season pack
     * instead of the largest file. [pickAudio] is the screen's picker: only a real set of
     * options becomes a question.
     */
    suspend fun watch(
        result: SearchResult,
        titleId: Long? = null,
        continued: EpisodeRef? = null,
        pickAudio: suspend (List<AudioOption>) -> AudioOption?,
    ): WatchOutcome {
        val title = titleId?.let { id -> loadTitle(id) }
        val outcome = library.add(
            result = result,
            title = title,
            pick = { status, files ->
                // The card knows its title, so the episode mapping decides; the search
                // screen has none, and a season pack there starts at its earliest
                // episode rather than at whichever file is largest.
                val episodeFile = titleId?.let { id -> ports.episodes.startFile(id, status.hash, files, continued) }
                episodeFile ?: if (titleId == null) files.pickStart() else files.pickVideo()
            },
        )
        return when (outcome) {
            is LibraryResult.Added -> {
                play(outcome, result, titleId, pickAudio)
                WatchOutcome.Watching
            }

            is LibraryResult.Failed -> WatchOutcome.Failed(outcome.messageKey)
        }
    }

    private suspend fun loadTitle(titleId: Long): TitleRecord? = withContext(ioDispatcher) {
        runCatchingCancellable { titles.titleById(titleId) }
            .onFailure { logger.error(it) { "database: cannot read title $titleId" } }
            .getOrNull()
    }

    private suspend fun play(
        added: LibraryResult.Added,
        result: SearchResult,
        titleId: Long?,
        pickAudio: suspend (List<AudioOption>) -> AudioOption?,
    ) {
        when (val decision = loadDecision(added, result, titleId)) {
            is AudioStart.Remembered -> start(added, titleId, decision.studioId, decision.trackIndex)
            is AudioStart.TitleWide -> start(added, titleId, decision.studioId, null)
            is AudioStart.Options -> startOptions(added, titleId, decision.options, pickAudio)
        }
    }

    private suspend fun loadDecision(added: LibraryResult.Added, result: SearchResult, titleId: Long?): AudioStart {
        // Remembered for this file first, then for the title, then a fresh choice.
        val remembered = withContext(ioDispatcher) {
            runCatchingCancellable { progress.find(added.torrentHash, added.filePath) }
                .onFailure { logger.error(it) { "database: cannot read the remembered audio choice" } }
                .getOrNull()
        }
        val preferred = if (remembered?.audioStudioId == null && titleId != null) {
            withContext(ioDispatcher) {
                runCatchingCancellable { ports.audio.preferredStudioForTitle(titleId) }
                    .onFailure { logger.error(it) { "database: cannot read the title's audio choice" } }
                    .getOrNull()
            }
        } else {
            null
        }
        val options = if (remembered?.audioStudioId == null && preferred == null) {
            withContext(ioDispatcher) {
                runCatchingCancellable { ports.audio.optionsFor(result) }
                    .onFailure { logger.warn(it) { "audio: cannot read the audio options" } }
                    .getOrDefault(emptyList())
            }
        } else {
            emptyList()
        }
        return AudioStart.decide(
            rememberedStudioId = remembered?.audioStudioId,
            rememberedTrackIndex = remembered?.audioTrackIndex,
            titleStudioId = preferred,
            options = options,
        )
    }

    private suspend fun startOptions(
        added: LibraryResult.Added,
        titleId: Long?,
        options: List<AudioOption>,
        pickAudio: suspend (List<AudioOption>) -> AudioOption?,
    ) {
        when {
            options.isEmpty() -> start(added, titleId, null, null)
            options.size == 1 -> startPicked(added, titleId, options.single())
            else -> startPicked(added, titleId, pickAudio(options))
        }
    }

    private fun start(added: LibraryResult.Added, titleId: Long?, studioId: Long?, trackIndex: Int?) {
        ports.player.play(
            PlaybackRequest(
                torrentHash = added.torrentHash,
                filePath = added.filePath,
                fileIndex = added.fileId,
                fallbackFile = TorrentFile(added.fileId, added.filePath),
                titleId = titleId,
                audioStudioId = studioId,
                audioTrackIndex = trackIndex,
            ),
        )
    }

    private suspend fun startPicked(added: LibraryResult.Added, titleId: Long?, option: AudioOption?) {
        if (option == null) {
            start(added, titleId, null, null)
            return
        }
        val studioId = withContext(ioDispatcher) {
            runCatchingCancellable { ports.audio.ensureStudio(option.matchedName) }
                .onFailure { logger.error(it) { "database: cannot save the audio studio" } }
                .getOrNull()
        }
        start(added, titleId, studioId ?: option.studioId, option.audioTrackIndex)
    }
}
