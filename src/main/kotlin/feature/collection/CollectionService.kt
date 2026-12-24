package com.github.korurg.feature.collection

import com.github.korurg.database.domain.application.TitleStatusRecord
import com.github.korurg.feature.collection.catalog.CollectionCatalogService
import com.github.korurg.feature.collection.domain.CollectionPage
import com.github.korurg.feature.collection.domain.CollectionPlayOutcome
import com.github.korurg.feature.collection.domain.CollectionQuery
import com.github.korurg.feature.collection.domain.CollectionStatusRules
import com.github.korurg.feature.collection.domain.TitleStatusState
import com.github.korurg.feature.collection.mapper.collectionItems
import com.github.korurg.feature.collection.mapper.collectionPage
import com.github.korurg.feature.collection.mapper.collectionPlaybackRequest
import com.github.korurg.feature.collection.mapper.isPlaybackAvailable
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.status.TitleStatus
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * The collection module: the screen scenario and title status transitions behind one interface.
 *
 * Page reads take one catalog snapshot, initialize missing legacy statuses and build items
 * from that same data. Playback and history deletion resolve only the requested title's
 * history. Initial statuses and playback settlement share one signal builder and one ended
 * series classification.
 */
class CollectionService internal constructor(
    private val catalog: CollectionCatalogService,
    private val playback: PlaybackService,
    torrServer: TorrServerService,
    scope: CoroutineScope,
    language: () -> Language,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val languageProvider: () -> Language = language

    /** Whether TorrServer is running and collection playback can start now. */
    internal val playbackAvailable: StateFlow<Boolean> = torrServer.state
        .map { state -> state.isPlaybackAvailable() }
        .stateIn(scope, SharingStarted.Eagerly, torrServer.state.value.isPlaybackAvailable())

    /** Loads one section slice; `null` when the database read or status backfill failed. */
    internal suspend fun load(query: CollectionQuery): CollectionPage? = withContext(ioDispatcher) {
        runCatchingCancellable {
            val snapshot = catalog.snapshot()
            collectionPage(query, collectionItems(snapshot, languageProvider()))
        }
            .onFailure { logger.error(it) { "collection: cannot load collection" } }
            .getOrNull()
    }

    /**
     * Plays the latest watched file of [titleId].
     *
     * [restartFromBeginning] starts the file from zero instead of its saved position.
     * The outcome is [CollectionPlayOutcome.STARTED] once the request is handed to the player.
     */
    internal suspend fun play(titleId: Long, restartFromBeginning: Boolean = false): CollectionPlayOutcome =
        withContext(ioDispatcher) {
            if (!playbackAvailable.value) {
                logger.warn { "collection: cannot play title $titleId: TorrServer is unavailable" }
                return@withContext CollectionPlayOutcome.UNAVAILABLE
            }
            val lookup = runCatchingCancellable { catalog.latestHistory(titleId) }
                .onFailure { logger.error(it) { "collection: cannot read history of title $titleId for playback" } }
            if (lookup.isFailure) return@withContext CollectionPlayOutcome.FAILED
            val latest = lookup.getOrNull() ?: run {
                logger.warn { "collection: cannot play title $titleId: history is empty" }
                return@withContext CollectionPlayOutcome.NO_HISTORY
            }
            runCatching {
                playback.play(collectionPlaybackRequest(titleId, latest, restartFromBeginning))
                CollectionPlayOutcome.STARTED
            }.onFailure {
                logger.error(it) { "collection: cannot start playback of title $titleId" }
            }.getOrDefault(CollectionPlayOutcome.FAILED)
        }

    /** Deletes watch progress of [titleId], keeping its status and favourite mark. */
    internal suspend fun deleteHistory(titleId: Long): Result<Unit> = withContext(ioDispatcher) {
        runCatchingCancellable { catalog.deleteHistory(titleId) }
            .map { }
            .onFailure { logger.error(it) { "collection: cannot delete history of title $titleId" } }
    }

    /** Current status and favourite mark of [titleId]; empty when nothing is stored. */
    suspend fun stateOf(titleId: Long): TitleStatusState = withContext(ioDispatcher) {
        runCatchingCancellable { catalog.statusOf(titleId)?.toState() ?: TitleStatusState() }
            .onFailure { logger.error(it) { "collection: cannot read status of title $titleId" } }
            .getOrDefault(TitleStatusState())
    }

    /** Sets [status] of [titleId], keeping its favourite mark; `null` when the write failed. */
    suspend fun setStatus(titleId: Long, status: TitleStatus): TitleStatusState? = withContext(ioDispatcher) {
        runCatchingCancellable { catalog.setStatus(titleId, status).toState() }
            .onFailure { logger.error(it) { "collection: cannot save status of title $titleId" } }
            .getOrNull()
    }

    /** Sets or clears the favourite mark of [titleId], keeping its status; `null` when the write failed. */
    suspend fun setFavorite(titleId: Long, favorite: Boolean): TitleStatusState? = withContext(ioDispatcher) {
        runCatchingCancellable { catalog.setFavorite(titleId, favorite)?.toState() ?: TitleStatusState() }
            .onFailure { logger.error(it) { "collection: cannot save favorite of title $titleId" } }
            .getOrNull()
    }

    /** Moves [titleId] to [TitleStatus.WATCHING] when a playback session starts. */
    suspend fun onPlaybackStarted(titleId: Long) {
        withContext(ioDispatcher) {
            runCatchingCancellable { catalog.setStatus(titleId, TitleStatus.WATCHING) }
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

    private fun settleAfterPlayback(titleId: Long) {
        val title = catalog.titleById(titleId) ?: run {
            logger.warn { "collection: title $titleId is not stored, finish status is not updated" }
            return
        }
        val next = CollectionStatusRules.statusOf(catalog.settleSignal(titleId, title))
            ?: TitleStatus.WATCHING
        catalog.setStatus(titleId, next)
    }

    private fun TitleStatusRecord.toState(): TitleStatusState = TitleStatusState(status = status, favorite = favorite)
}
