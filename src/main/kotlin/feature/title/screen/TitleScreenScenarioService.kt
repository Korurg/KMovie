package com.github.korurg.feature.title.screen

import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.collection.domain.TitleStatusState
import com.github.korurg.feature.episodes.EpisodeCatalogService
import com.github.korurg.feature.episodes.domain.TitleCardBuilder
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.title.TitleService
import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleCatalog
import com.github.korurg.feature.title.domain.TitleCatalogUpdate
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleLoadResult
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitleReloadResult
import com.github.korurg.feature.title.domain.TitleTorrent
import com.github.korurg.feature.title.mapper.toCatalog
import com.github.korurg.feature.title.mapper.toEpisodeResumeFile
import com.github.korurg.feature.title.mapper.toEpisodeTarget
import com.github.korurg.feature.title.mapper.toModel
import com.github.korurg.feature.title.mapper.toTmdbSeasons
import com.github.korurg.feature.tmdb.domain.TmdbCatalogUpdate
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.status.TitleStatus
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

private val logger = KotlinLogging.logger {}

/** Card load, collection status, adding state and resume playback of the title screen. */
class TitleScreenScenarioService internal constructor(
    private val titleService: TitleService,
    private val episodes: EpisodeCatalogService,
    private val collection: CollectionService,
    private val playback: PlaybackService,
    private val libraryAdd: LibraryAddService,
    private val loading: TitleScenarioLoadingService,
) {
    /** Collection status and favourite mark of [titleId]. */
    suspend fun titleStatus(titleId: Long): TitleStatusState = collection.stateOf(titleId)

    /** Saves [status] of [titleId]; `false` when the write failed. */
    suspend fun setStatus(titleId: Long, status: TitleStatus): Boolean = collection.setStatus(titleId, status) != null

    /** Saves the favourite mark of [titleId]; `false` when the write failed. */
    suspend fun setFavorite(titleId: Long, favorite: Boolean): Boolean =
        collection.setFavorite(titleId, favorite) != null

    /** The session currently playing, `null` when none. */
    val activePlayback: StateFlow<PlaybackRequest?> get() = playback.active

    /** Keys of releases that are being added to the library right now. */
    val adding: StateFlow<Set<String>> get() = libraryAdd.inProgress

    /** Emits the refreshed title when stored TMDB details or episodes are updated in the background. */
    val catalogUpdates: Flow<TitleCatalogUpdate> get() = loading.catalogUpdates

    /** Continues the file the card was opened from. */
    fun playResume(titleId: Long?, resume: TitleCardModel.ResumeFile?, resumeFileIndex: Int) {
        val file = resume ?: return
        playback.play(
            PlaybackRequest(
                torrentHash = file.torrentHash,
                filePath = file.filePath,
                fileIndex = resumeFileIndex,
                fallbackFile = TorrentFile(resumeFileIndex, file.filePath),
                titleId = titleId,
                seasonNumber = file.season,
            ),
        )
    }

    suspend fun load(target: TitleOpenTarget): TitleLoadResult {
        val episodeTarget = target.toEpisodeTarget()
        val resolved = when (episodeTarget) {
            is TitleTarget.Tmdb -> episodeTarget

            is TitleTarget.Release, is TitleTarget.Resume ->
                runCatchingCancellable { titleService.tmdbTargetOf(episodeTarget) }
                    .onFailure { logger.error(it) { "tmdb: cannot resolve the TMDB target" } }
                    .getOrNull()
        }
        val (details, detailsError) = loading.loadDetails(resolved)
        val stored = titleService.ensureTitle(episodeTarget, details)
        val card = TitleCardBuilder.build(episodeTarget, details).toModel()
        if (stored != null && details != null && titleService.isReleaseBorn(stored)) {
            titleService.attachMetadata(stored, details)
        }
        var catalog = details?.seasons.orEmpty().toCatalog()
        var episodesModel = TitleEpisodesModel.EMPTY
        var torrents: List<TitleTorrent> = emptyList()
        var resumeFileIndex = 0
        if (stored != null) {
            torrents = titleService.torrentsOf(stored.id)
            // Seasons and episode names come from the database first; only a season
            // without stored episodes waits for TMDB, the rest refreshes in background.
            val seasons = episodes.prepareCatalog(stored.id, details)
            val files = loading.filesOf(stored.id)
            val block = episodes.block(stored.id, seasons, files, card.resumeFile?.toEpisodeResumeFile())
            episodesModel = block.toModel()
            catalog = seasons.toCatalog()
            resumeFileIndex = loading.resolveResumeFileIndex(card.resumeFile)
        }
        val titleStatus = stored?.let { collection.stateOf(it.id) }
        return TitleLoadResult(
            storedTitleId = stored?.id,
            card = card,
            episodes = episodesModel,
            torrents = torrents,
            detailsError = detailsError,
            catalogKey = resolved?.let { TmdbCatalogUpdate(it.type, it.id).key },
            catalog = catalog,
            resumeFileIndex = resumeFileIndex,
            status = titleStatus?.status,
            favorite = titleStatus?.favorite == true,
        )
    }

    suspend fun reload(
        titleId: Long,
        catalog: TitleCatalog,
        resumeFile: TitleCardModel.ResumeFile?,
        includeResumeFile: Boolean,
    ): TitleReloadResult {
        val files = loading.filesOf(titleId)
        val resume = if (includeResumeFile) resumeFile?.toEpisodeResumeFile() else null
        val block = episodes.block(titleId, catalog.toTmdbSeasons(), files, resume)
        val torrents = titleService.torrentsOf(titleId)
        return TitleReloadResult(episodes = block.toModel(), torrents = torrents)
    }
}
