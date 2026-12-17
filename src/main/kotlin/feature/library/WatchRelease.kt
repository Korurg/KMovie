package com.github.korurg.feature.library

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.audio.domain.AudioOption
import com.github.korurg.feature.episodes.EpisodeCatalog
import com.github.korurg.feature.episodes.domain.EpisodeRef
import com.github.korurg.feature.episodes.pickStart
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.domain.PlaybackRequest
import com.github.korurg.feature.title.TitleService
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.shared.torrent.pickVideo
import com.github.korurg.ui.MessageKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * "Watch this release", in one place.
 *
 * The search screen and the title card each had their own copy of this pipeline, and
 * they had already diverged: the card picked a file by the continued episode and looked
 * up the title-wide dubbing preference, the search screen did neither. Here the
 * pipeline is: add to the library → choose the file (the episode for a series) → choose
 * the dubbing (remembered → title-wide → picker) → start the player.
 *
 * Returns a i18n key describing what happened; the screen shows it and localizes it.
 */
class WatchRelease(
    private val library: LibraryService,
    private val titleService: TitleService,
    private val catalog: EpisodeCatalog,
    private val progress: WatchProgressRepository,
    private val audio: AudioService,
    private val player: PlaybackService,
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
    ): MessageKey {
        val title = titleId?.let { id -> withContext(Dispatchers.IO) { titleService.titleById(id) } }
        val outcome = library.add(
            result = result,
            title = title,
            pick = { status, files ->
                // The card knows its title, so the episode mapping decides; the search
                // screen has none, and a season pack there starts at its earliest
                // episode rather than at whichever file is largest.
                val episodeFile = titleId?.let { id -> catalog.startFile(id, status.hash, files, continued) }
                episodeFile ?: if (titleId == null) files.pickStart() else files.pickVideo()
            },
        )
        return when (outcome) {
            is LibraryResult.Added -> {
                play(outcome, result, titleId, pickAudio)
                MessageKey.WATCHING
            }

            is LibraryResult.Failed -> MessageKey.of(outcome.messageKey) ?: MessageKey.TORRENT_ADD_FAILED
        }
    }

    private suspend fun play(
        added: LibraryResult.Added,
        result: SearchResult,
        titleId: Long?,
        pickAudio: suspend (List<AudioOption>) -> AudioOption?,
    ) {
        fun start(studioId: Long?, trackIndex: Int?) {
            player.play(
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

        suspend fun startPicked(option: AudioOption?) {
            if (option == null) {
                start(null, null)
                return
            }
            val studio = withContext(Dispatchers.IO) {
                runCatching { audio.ensureStudio(option.matchedName) }.getOrNull()
            }
            start(studio?.id ?: option.studioId, option.audioTrackIndex)
        }

        // Remembered for this file first, then for the title, then a fresh choice.
        val remembered = withContext(Dispatchers.IO) {
            runCatching { progress.find(added.torrentHash, added.filePath) }.getOrNull()
        }
        val preferred = if (remembered?.audioStudioId == null && titleId != null) {
            withContext(Dispatchers.IO) {
                runCatching { audio.preferredForTitle(titleId) }.getOrNull()
            }
        } else {
            null
        }
        val options = if (remembered?.audioStudioId == null && preferred == null) {
            withContext(Dispatchers.IO) {
                runCatching { audio.optionsFor(result) }.getOrDefault(emptyList())
            }
        } else {
            emptyList()
        }
        when (
            val decision = AudioStart.decide(
                rememberedStudioId = remembered?.audioStudioId,
                rememberedTrackIndex = remembered?.audioTrackIndex,
                titleStudioId = preferred?.id,
                options = options,
            )
        ) {
            is AudioStart.Remembered -> start(decision.studioId, decision.trackIndex)

            is AudioStart.TitleWide -> start(decision.studioId, null)

            is AudioStart.Options -> when {
                decision.options.isEmpty() -> start(null, null)
                decision.options.size == 1 -> startPicked(decision.options.single())
                else -> startPicked(pickAudio(decision.options))
            }
        }
    }
}
