package com.github.korurg.feature.library

import com.github.korurg.database.TitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.feature.library.domain.AudioStart
import com.github.korurg.feature.library.domain.LibraryFailure
import com.github.korurg.feature.library.domain.LibraryResult
import com.github.korurg.feature.library.domain.WatchOutcome
import com.github.korurg.feature.library.domain.WatchReleasePorts
import com.github.korurg.feature.torrserver.domain.TorrentSnapshot
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.episode.pickStart
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.release.SearchResult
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
 * the dubbing (remembered → season → title-wide → picker) → start the player.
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
     * instead of the largest file. [seasonNumber] is the season being started, known by
     * the card; it enables remembering the pick for the season. [pickAudio] is the
     * screen's picker: only a real set of options becomes a question.
     */
    suspend fun watch(
        result: SearchResult,
        titleId: Long? = null,
        continued: EpisodeRef? = null,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
        seasonNumber: Int? = null,
    ): WatchOutcome = watchWithFilePick(result, titleId, seasonNumber, pickAudio) { status, files ->
        // The card knows its title, so the episode mapping decides; the search
        // screen has none, and a season pack there starts at its earliest
        // episode rather than at whichever file is largest.
        val episodeFile = titleId?.let { id -> ports.episodes.startFile(id, status.hash, files, continued) }
        episodeFile ?: if (titleId == null) files.pickStart() else files.pickVideo()
    }

    /**
     * Watches [result] for exactly [episode] of its series.
     *
     * Unlike [watch], a torrent that does not hold this episode fails instead of
     * falling back to the earliest file: the user picked the row and must not get
     * another episode silently.
     */
    suspend fun watchEpisode(
        result: SearchResult,
        titleId: Long?,
        episode: EpisodeRef,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
        seasonNumber: Int? = null,
    ): WatchOutcome {
        val id = titleId ?: return WatchOutcome.Failed(LibraryFailure.EPISODE_NOT_FOUND)
        var episodeMissing = false
        val outcome = watchWithFilePick(result, id, seasonNumber, pickAudio) { status, files ->
            ports.episodes.startEpisodeFile(id, status.hash, files, episode).also { file ->
                if (file == null) episodeMissing = true
            }
        }
        return if (episodeMissing && outcome is WatchOutcome.Failed && outcome.reason == LibraryFailure.NO_VIDEO) {
            WatchOutcome.Failed(LibraryFailure.EPISODE_NOT_FOUND)
        } else {
            outcome
        }
    }

    private suspend fun watchWithFilePick(
        result: SearchResult,
        titleId: Long?,
        seasonNumber: Int?,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
        pick: suspend (TorrentSnapshot, List<TorrentFile>) -> TorrentFile?,
    ): WatchOutcome {
        val title = titleId?.let { id -> loadTitle(id) }
        val outcome = library.add(result = result, title = title, pick = pick)
        return when (outcome) {
            is LibraryResult.Added -> {
                play(outcome, result, titleId, seasonNumber, pickAudio)
                WatchOutcome.Watching
            }

            is LibraryResult.Failed -> WatchOutcome.Failed(outcome.reason)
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
        seasonNumber: Int?,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
    ) {
        when (val decision = loadDecision(added, result, titleId, seasonNumber)) {
            is AudioStart.Remembered -> start(
                added,
                titleId,
                seasonNumber,
                StartAudio(decision.studioId, decision.trackIndex, rememberForSeason = false),
            )

            is AudioStart.SeasonWide -> start(
                added,
                titleId,
                seasonNumber,
                StartAudio(decision.studioId, null, rememberForSeason = false),
            )

            is AudioStart.TitleWide -> start(
                added,
                titleId,
                seasonNumber,
                StartAudio(decision.studioId, null, rememberForSeason = false),
            )

            is AudioStart.Options -> startOptions(added, titleId, seasonNumber, decision.options, pickAudio)
        }
    }

    private suspend fun loadDecision(
        added: LibraryResult.Added,
        result: SearchResult,
        titleId: Long?,
        seasonNumber: Int?,
    ): AudioStart {
        // Remembered for this file first, then for the season, then for the title, then a fresh choice.
        val remembered = withContext(ioDispatcher) {
            runCatchingCancellable { progress.find(added.torrentHash, added.filePath) }
                .onFailure { logger.error(it) { "database: cannot read the remembered audio choice" } }
                .getOrNull()
        }
        val seasonPreferred = if (remembered?.audioStudioId == null && titleId != null && seasonNumber != null) {
            withContext(ioDispatcher) {
                runCatchingCancellable { ports.audio.preferredStudioForSeason(titleId, seasonNumber) }
                    .onFailure { logger.error(it) { "database: cannot read the season's audio choice" } }
                    .getOrNull()
            }
        } else {
            null
        }
        val preferred = if (remembered?.audioStudioId == null && seasonPreferred == null && titleId != null) {
            withContext(ioDispatcher) {
                runCatchingCancellable { ports.audio.preferredStudioForTitle(titleId) }
                    .onFailure { logger.error(it) { "database: cannot read the title's audio choice" } }
                    .getOrNull()
            }
        } else {
            null
        }
        val options = if (remembered?.audioStudioId == null && seasonPreferred == null && preferred == null) {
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
            seasonStudioId = seasonPreferred,
            titleStudioId = preferred,
            options = options,
        )
    }

    private suspend fun startOptions(
        added: LibraryResult.Added,
        titleId: Long?,
        seasonNumber: Int?,
        options: List<AudioOption>,
        pickAudio: suspend (AudioChoiceRequest) -> AudioChoiceResult?,
    ) {
        when {
            options.isEmpty() -> start(
                added,
                titleId,
                seasonNumber,
                StartAudio(null, null, rememberForSeason = false),
            )

            options.size == 1 -> startPicked(
                added,
                titleId,
                seasonNumber,
                AudioChoiceResult(options.single(), rememberForSeason = false),
            )

            else -> startPicked(
                added,
                titleId,
                seasonNumber,
                pickAudio(
                    AudioChoiceRequest(
                        options = options,
                        canRememberForSeason = titleId != null && seasonNumber != null,
                    ),
                ),
            )
        }
    }

    private fun start(added: LibraryResult.Added, titleId: Long?, seasonNumber: Int?, audio: StartAudio) {
        ports.player.play(
            PlaybackRequest(
                torrentHash = added.torrentHash,
                filePath = added.filePath,
                fileIndex = added.fileId,
                fallbackFile = TorrentFile(added.fileId, added.filePath),
                titleId = titleId,
                audioStudioId = audio.studioId,
                audioTrackIndex = audio.trackIndex,
                seasonNumber = seasonNumber,
                rememberForSeason = audio.rememberForSeason,
            ),
        )
    }

    private suspend fun startPicked(
        added: LibraryResult.Added,
        titleId: Long?,
        seasonNumber: Int?,
        result: AudioChoiceResult?,
    ) {
        if (result == null) {
            start(added, titleId, seasonNumber, StartAudio(null, null, rememberForSeason = false))
            return
        }
        val option = result.option
        val studioId = withContext(ioDispatcher) {
            runCatchingCancellable { ports.audio.ensureStudio(option.matchedName) }
                .onFailure { logger.error(it) { "database: cannot save the audio studio" } }
                .getOrNull()
        } ?: option.studioId
        val seasonTarget = if (result.rememberForSeason) {
            titleId?.let { id -> seasonNumber?.let { season -> id to season } }
        } else {
            null
        }
        if (seasonTarget != null && studioId != null) {
            withContext(ioDispatcher) {
                runCatchingCancellable {
                    ports.audio.rememberSeasonChoice(seasonTarget.first, seasonTarget.second, studioId)
                }.onFailure { logger.error(it) { "database: cannot save the season's audio choice" } }
            }
        }
        start(
            added,
            titleId,
            seasonNumber,
            StartAudio(studioId, option.audioTrackIndex, result.rememberForSeason),
        )
    }

    /** Audio fields of a playback start request. */
    private data class StartAudio(
        /** Studio ID. */
        val studioId: Long?,
        /** Track index. */
        val trackIndex: Int?,
        /** Whether to remember for the season. */
        val rememberForSeason: Boolean,
    )
}
