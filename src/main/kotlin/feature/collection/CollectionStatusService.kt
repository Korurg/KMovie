package com.github.korurg.feature.collection

import com.github.korurg.database.EpisodeRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.database.TmdbTitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.TitleStatusRecord
import com.github.korurg.feature.collection.domain.CollectionStatusRules
import com.github.korurg.feature.collection.domain.CollectionTitleSignal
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
        val signal = when (title.mediaType) {
            MediaType.MOVIE -> CollectionTitleSignal(
                mediaType = MediaType.MOVIE,
                started = true,
                completed = true,
            )

            MediaType.TV -> seriesSignal(titleId)
        }
        val next = CollectionStatusRules.statusOf(signal) ?: TitleStatus.WATCHING
        statuses.setStatus(titleId, next)
    }

    private fun seriesSignal(titleId: Long): CollectionTitleSignal {
        val storedEpisodes = episodes.episodesOf(titleId).filter { it.episodeNumber != null }
        val watched = if (storedEpisodes.isEmpty()) {
            emptyMap()
        } else {
            progress.byEpisodes(storedEpisodes.map { it.id })
        }
        val watchedIds = storedEpisodes.filter { episode ->
            watched[episode.id].orEmpty().any { it.finished }
        }.map { it.id }.toSet()
        val tmdbId = titles.tmdbId(titleId)
        val tmdbTitle = tmdbId?.let { tmdbTitles.findTitle(MediaType.TV, it) }
        return CollectionStatusRules.seriesSignal(
            episodeIds = storedEpisodes.map { it.id },
            watchedEpisodeIds = watchedIds,
            historyFinished = true,
            hasTmdbEpisodes = tmdbId != null && storedEpisodes.isNotEmpty(),
            tmdbEnded = tmdbTitle?.status?.let(::isEndedStatus),
        )
    }

    private fun isEndedStatus(status: String): Boolean =
        status.equals(STATUS_ENDED, true) || status.equals(STATUS_CANCELED, true)

    private fun TitleStatusRecord.toState(): TitleStatusState = TitleStatusState(status = status, favorite = favorite)

    private companion object {
        const val STATUS_ENDED = "Ended"
        const val STATUS_CANCELED = "Canceled"
    }
}
