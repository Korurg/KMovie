package com.github.korurg.feature.collection

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.TitleStatusRecord
import com.github.korurg.feature.collection.domain.TitleStatusState
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Collection status and favourite mark of titles, and the playback transitions.
 *
 * A title has one stored status; manual choices from the title card and playback
 * events write the same value. Starting a playback moves the title to
 * [TitleStatus.WATCHING] while keeping the favourite mark. Finishing a film settles it
 * as [TitleStatus.WATCHED]; a series becomes watched or awaiting continuation once
 * all stored episodes are finished, depending on its stored TMDB status.
 */
class CollectionStatusService(
    private val statuses: TitleStatusRepository,
    private val titles: TitleRepository,
    private val episodes: EpisodeRepository,
    private val progress: WatchProgressRepository,
    private val tmdbTitles: TmdbTitleRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Current status and favourite mark of [titleId]; empty when nothing is stored. */
    suspend fun stateOf(titleId: Long): TitleStatusState = withContext(ioDispatcher) {
        runCatchingCancellable { readState(titleId) }
            .onFailure { logger.error(it) { "collection: cannot read status of title $titleId" } }
            .getOrDefault(TitleStatusState())
    }

    /** Sets [status] of [titleId], keeping its favourite mark; `null` when the write failed. */
    suspend fun setStatus(titleId: Long, status: TitleStatus): TitleStatusState? = withContext(ioDispatcher) {
        runCatchingCancellable { statuses.setStatus(titleId, status).toState() }
            .onFailure { logger.error(it) { "collection: cannot save status of title $titleId" } }
            .getOrNull()
    }

    /** Sets or clears the favourite mark of [titleId], keeping its status; `null` when the write failed. */
    suspend fun setFavorite(titleId: Long, favorite: Boolean): TitleStatusState? = withContext(ioDispatcher) {
        runCatchingCancellable { statuses.setFavorite(titleId, favorite)?.toState() ?: TitleStatusState() }
            .onFailure { logger.error(it) { "collection: cannot save favorite of title $titleId" } }
            .getOrNull()
    }

    /** Moves [titleId] to [TitleStatus.WATCHING] when a playback session starts. */
    suspend fun onPlaybackStarted(titleId: Long) {
        withContext(ioDispatcher) {
            runCatchingCancellable { statuses.setStatus(titleId, TitleStatus.WATCHING) }
                .onFailure { logger.error(it) { "collection: cannot mark title $titleId as watching" } }
        }
    }

    /** Settles the status of [titleId] when a playback file finishes. */
    suspend fun onPlaybackFinished(titleId: Long) {
        withContext(ioDispatcher) {
            runCatchingCancellable { settleAfterPlayback(titleId) }
                .onFailure { logger.error(it) { "collection: cannot settle status of title $titleId after playback" } }
        }
    }

    private fun readState(titleId: Long): TitleStatusState = statuses.find(titleId)?.toState() ?: TitleStatusState()

    private fun settleAfterPlayback(titleId: Long) {
        val title = titles.titleById(titleId) ?: run {
            logger.warn { "collection: title $titleId is not stored, finish status is not updated" }
            return
        }
        val next = when (title.mediaType) {
            MediaType.MOVIE -> TitleStatus.WATCHED
            MediaType.TV -> settleSeries(titleId)
        }
        statuses.setStatus(titleId, next)
    }

    private fun settleSeries(titleId: Long): TitleStatus {
        val storedEpisodes = episodes.episodesOf(titleId).filter { it.episodeNumber != null }
        if (storedEpisodes.isEmpty()) return TitleStatus.WATCHED
        val watched = progress.byEpisodes(storedEpisodes.map { it.id })
        val allWatched = storedEpisodes.all { episode ->
            watched[episode.id].orEmpty().any { it.finished }
        }
        if (!allWatched) return TitleStatus.WATCHING
        val tmdbId = titles.tmdbId(titleId) ?: return TitleStatus.WATCHED
        val tmdbStatus = tmdbTitles.findTitle(MediaType.TV, tmdbId)?.status
        val ended = tmdbStatus == null ||
            tmdbStatus.equals(STATUS_ENDED, true) ||
            tmdbStatus.equals(STATUS_CANCELED, true)
        return if (ended) TitleStatus.WATCHED else TitleStatus.AWAITING
    }

    private fun TitleStatusRecord.toState(): TitleStatusState = TitleStatusState(status = status, favorite = favorite)

    private companion object {
        const val STATUS_ENDED = "Ended"
        const val STATUS_CANCELED = "Canceled"
    }
}
