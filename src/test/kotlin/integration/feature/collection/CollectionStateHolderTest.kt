package com.github.korurg.integration.feature.collection

import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.application.WatchStartRequest
import com.github.korurg.feature.collection.CollectionActionService
import com.github.korurg.feature.collection.CollectionBackfillService
import com.github.korurg.feature.collection.CollectionHistoryService
import com.github.korurg.feature.collection.CollectionItemService
import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.collection.domain.CollectionItem
import com.github.korurg.feature.collection.domain.CollectionPage
import com.github.korurg.feature.collection.domain.CollectionPlayOutcome
import com.github.korurg.feature.collection.domain.CollectionPlaybackPort
import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.feature.collection.domain.CollectionSort
import com.github.korurg.feature.collection.ui.CollectionIntent
import com.github.korurg.feature.collection.ui.CollectionItemUiState
import com.github.korurg.feature.collection.ui.CollectionStateHolder
import com.github.korurg.feature.collection.ui.CollectionViewMode
import com.github.korurg.integration.database.EpisodeDatabaseFixture
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.status.TitleStatus
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Collection screen state against the real database: default view modes and their
 * per-section toggles, section switching keeping search/sort, paging and errors,
 * pending removal and playback/history actions.
 */
class CollectionStateHolderTest : EpisodeDatabaseFixture() {

    private val dispatcher = testUnconfinedDispatcher()
    private val playback = FakePlaybackPort()
    private val history = CollectionHistoryService(titles, links, releases, progress, dispatcher)
    private val collectionService = CollectionService(
        historyService = history,
        backfillService = CollectionBackfillService(statuses, titles, collection, dispatcher),
        itemService = CollectionItemService(
            titles = titles,
            links = links,
            collection = collection,
            language = { Language.RU },
            ioDispatcher = dispatcher,
        ),
        ioDispatcher = dispatcher,
    )
    private val actionService = CollectionActionService(
        historyService = history,
        progress = progress,
        playbackPort = playback,
        ioDispatcher = dispatcher,
    )
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val holder = CollectionStateHolder(collectionService, actionService, scope)

    @AfterTest
    fun stopScope() {
        scope.cancel()
    }

    private fun saveMovie(name: String, status: TitleStatus? = null, now: Long = 0): Long {
        val id = titles.saveReleaseTitle(MediaType.MOVIE, name, 2020).id
        if (status != null) statuses.setStatus(id, status, now = now)
        return id
    }

    private fun saveSeries(name: String): Long = titles.saveReleaseTitle(MediaType.TV, name, 2020).id

    private fun addEpisodes(titleId: Long, count: Int): List<Long> =
        episodes.saveEpisodes(titleId, (1..count).map { EpisodeKey(season = 1, episode = it) }).map { it.id }

    private fun watch(hash: String, path: String, index: Int, episodeId: Long) {
        progress.markWatched(WatchStartRequest(hash, path, index, episodeId = episodeId))
    }

    private fun pageItem(titleId: Long): CollectionItem = CollectionItem(
        titleId = titleId,
        name = "Item $titleId",
        mediaType = MediaType.MOVIE,
        tmdbId = null,
        releaseYear = 2024,
        posterPath = null,
        status = TitleStatus.PLANNED,
        favorite = false,
        watchedEpisodes = 0,
        totalEpisodes = 0,
        lastSeasonNumber = null,
        lastEpisodeNumber = null,
        positionSeconds = 0,
        durationSeconds = 0,
        watchCount = 0,
        lastActivityAt = titleId,
        resumeTorrentHash = null,
        resumeFilePath = null,
        resumeFileIndex = 0,
        resumeFinished = false,
    )

    private fun page(vararg items: CollectionItem): CollectionPage = CollectionPage(
        items = items.toList(),
        total = items.size,
        counts = mapOf(CollectionSection.PLANNED to items.size),
        hasMore = false,
    )

    private fun uiItem(titleId: Long = 7): CollectionItemUiState = CollectionItemUiState(
        titleId = titleId,
        name = "Item $titleId",
        mediaType = MediaType.MOVIE,
        tmdbId = null,
        releaseYear = 2024,
        posterPath = null,
        status = TitleStatus.PLANNED,
        favorite = false,
        watchedEpisodes = 0,
        totalEpisodes = 0,
        lastSeasonNumber = null,
        lastEpisodeNumber = null,
        positionSeconds = 0,
        durationSeconds = 0,
        watchCount = 0,
        lastActivityAt = titleId,
        hasHistory = true,
        resumeFinished = false,
    )

    @Test
    fun `default view modes match sections and toggle independently`() {
        assertEquals(
            mapOf(
                CollectionSection.WATCHING to CollectionViewMode.LIST,
                CollectionSection.WATCHED to CollectionViewMode.GRID,
                CollectionSection.AWAITING to CollectionViewMode.GRID,
                CollectionSection.PLANNED to CollectionViewMode.GRID,
                CollectionSection.DROPPED to CollectionViewMode.LIST,
                CollectionSection.POSTPONED to CollectionViewMode.LIST,
                CollectionSection.FAVORITE to CollectionViewMode.GRID,
            ),
            holder.state.value.viewModes,
        )
        holder.onScreenEntered()
        holder.onViewModeToggle()
        assertEquals(CollectionViewMode.GRID, holder.state.value.viewModes[CollectionSection.WATCHING])
        assertEquals(CollectionViewMode.LIST, holder.state.value.viewModes[CollectionSection.DROPPED])
        holder.onSectionSelected(CollectionSection.WATCHED)
        holder.onViewModeToggle()
        assertEquals(CollectionViewMode.LIST, holder.state.value.viewModes[CollectionSection.WATCHED])
        assertEquals(CollectionViewMode.GRID, holder.state.value.viewModes[CollectionSection.WATCHING])
        assertEquals(CollectionViewMode.GRID, holder.state.value.viewModes[CollectionSection.FAVORITE])
    }

    @Test
    fun `section switching keeps search and sort and reloads through the service`() = runBlocking {
        val dune = saveMovie("Dune", TitleStatus.PLANNED, now = 100)
        val matrix = saveMovie("Matrix", TitleStatus.PLANNED, now = 200)
        val duneTwo = saveMovie("Dune Two", TitleStatus.PLANNED, now = 300)
        holder.onScreenEntered()
        holder.onSectionSelected(CollectionSection.PLANNED)
        assertEquals(listOf(duneTwo, matrix, dune), holder.state.value.items.map { it.titleId })
        assertEquals(3, holder.state.value.total)
        assertEquals(3, holder.state.value.counts[CollectionSection.PLANNED])

        holder.onQueryChanged("dune")
        assertEquals(listOf(duneTwo, dune), holder.state.value.items.map { it.titleId })
        assertEquals(2, holder.state.value.total)

        holder.onSortChanged(CollectionSort.OLDEST)
        assertEquals(listOf(dune, duneTwo), holder.state.value.items.map { it.titleId })

        holder.onSectionSelected(CollectionSection.WATCHED)
        assertEquals("dune", holder.state.value.query)
        assertEquals(CollectionSort.OLDEST, holder.state.value.sort)
        assertTrue(holder.state.value.items.isEmpty())

        holder.onSectionSelected(CollectionSection.PLANNED)
        assertEquals(listOf(dune, duneTwo), holder.state.value.items.map { it.titleId })
        assertEquals("dune", holder.state.value.query)
        assertEquals(CollectionSort.OLDEST, holder.state.value.sort)
    }

    @Test
    fun `load more appends the next page and clears hasMore`() = runBlocking {
        repeat(21) { index -> saveMovie("Movie $index", TitleStatus.PLANNED, now = index.toLong()) }
        holder.onScreenEntered()
        holder.onSectionSelected(CollectionSection.PLANNED)
        assertEquals(20, holder.state.value.items.size)
        assertEquals(21, holder.state.value.total)
        assertTrue(holder.state.value.hasMore)

        holder.onLoadMore()

        assertEquals(21, holder.state.value.items.size)
        assertEquals(21, holder.state.value.items.map { it.titleId }.toSet().size)
        assertEquals(21, holder.state.value.total)
        assertFalse(holder.state.value.hasMore)
        assertFalse(holder.state.value.loadingMore)
    }

    @Test
    fun `load failure sets error`() = runBlocking {
        holder.onScreenEntered()
        closeDatabase()
        holder.onIntent(CollectionIntent.Retry)
        assertEquals(MessageKey.COLLECTION_LOAD_FAILED, holder.state.value.error)
        assertFalse(holder.state.value.loading)
        assertTrue(holder.state.value.items.isEmpty())
    }

    @Test
    fun `load more failure keeps items and shows a notice`() = runBlocking {
        repeat(21) { index -> saveMovie("Movie $index", TitleStatus.PLANNED, now = index.toLong()) }
        holder.onScreenEntered()
        holder.onSectionSelected(CollectionSection.PLANNED)
        assertEquals(20, holder.state.value.items.size)
        closeDatabase()

        holder.onLoadMore()

        assertEquals(20, holder.state.value.items.size)
        assertEquals(MessageKey.COLLECTION_LOAD_FAILED, holder.state.value.notice)
        assertFalse(holder.state.value.loadingMore)
    }

    @Test
    fun `pending removal confirmation deletes history and action intents map outcomes`() = runBlocking {
        val titleId = saveSeries("Show")
        val episodeIds = addEpisodes(titleId, count = 2)
        statuses.setStatus(titleId, TitleStatus.WATCHING, now = 100)
        statuses.setFavorite(titleId, true, now = 150)
        watch("hash-show", "Show/S01E01.mkv", 1, episodeIds[0])
        watch("hash-show", "Show/S01E02.mkv", 2, episodeIds[1])
        holder.onScreenEntered()
        val item = holder.state.value.items.single()
        assertTrue(holder.state.value.playbackAvailable)
        assertTrue(item.hasHistory)

        holder.onIntent(CollectionIntent.Continue(item))
        holder.onIntent(CollectionIntent.WatchFromStart(item))
        assertEquals(2, playback.requests.size)
        assertEquals(titleId, playback.requests[0].titleId)
        assertFalse(playback.requests[0].restartFromBeginning)
        assertTrue(playback.requests[1].restartFromBeginning)

        holder.onIntent(CollectionIntent.RemoveRequested(item))
        assertEquals(item, holder.state.value.pendingRemoval)
        holder.onIntent(CollectionIntent.RemoveDismissed)
        assertNull(holder.state.value.pendingRemoval)
        holder.onIntent(CollectionIntent.RemoveRequested(item))
        holder.onIntent(CollectionIntent.RemoveConfirmed)

        assertNull(holder.state.value.pendingRemoval)
        assertEquals(MessageKey.COLLECTION_HISTORY_DELETED, holder.state.value.notice)
        assertTrue(progress.history().isEmpty())
        assertEquals(TitleStatus.WATCHING, statuses.find(titleId)?.status)
        assertTrue(statuses.find(titleId)?.favorite == true)
        val reloaded = holder.state.value.items.single { it.titleId == titleId }
        assertFalse(reloaded.hasHistory)
        assertEquals(0, reloaded.watchCount)

        holder.onIntent(CollectionIntent.NoticeDismissed)
        assertNull(holder.state.value.notice)
        playback.availability.value = false
        assertFalse(holder.state.value.playbackAvailable)
        holder.onIntent(CollectionIntent.Continue(reloaded))
        assertEquals(MessageKey.TORRSERVER_UNAVAILABLE, holder.state.value.notice)
        assertEquals(2, playback.requests.size)
        playback.availability.value = true
        holder.onIntent(CollectionIntent.Continue(reloaded))
        assertEquals(MessageKey.COLLECTION_PLAYBACK_NO_HISTORY, holder.state.value.notice)
    }

    @Test
    fun `screen exit cancels a pending load and re-entry loads again`() {
        val first = CompletableDeferred<CollectionPage?>()
        val second = CompletableDeferred<CollectionPage?>()
        val deferreds = mutableListOf(first, second)
        val mockService = mock<CollectionService> {
            on { load(any()) } doSuspendableAnswer { deferreds.removeAt(0).await() }
        }
        val localHolder = CollectionStateHolder(mockService, actionService, scope)
        localHolder.onScreenEntered()
        assertTrue(localHolder.state.value.loading)

        localHolder.onScreenExited()
        assertFalse(localHolder.state.value.loading)
        first.complete(page(pageItem(1)))
        assertTrue(localHolder.state.value.items.isEmpty())

        localHolder.onScreenEntered()
        second.complete(page(pageItem(2)))
        assertEquals(listOf(2L), localHolder.state.value.items.map { it.titleId })
        assertFalse(localHolder.state.value.loading)
    }

    @Test
    fun `a stale page response does not replace the current section`() {
        val first = CompletableDeferred<CollectionPage?>()
        val second = CompletableDeferred<CollectionPage?>()
        val deferreds = mutableListOf(first, second)
        val mockService = mock<CollectionService> {
            on { load(any()) } doSuspendableAnswer { deferreds.removeAt(0).await() }
        }
        val localHolder = CollectionStateHolder(mockService, actionService, scope)
        localHolder.onScreenEntered()
        localHolder.onSectionSelected(CollectionSection.PLANNED)

        second.complete(page(pageItem(2)))
        assertEquals(listOf(2L), localHolder.state.value.items.map { it.titleId })
        first.complete(page(pageItem(1)))
        assertEquals(listOf(2L), localHolder.state.value.items.map { it.titleId })
        assertFalse(localHolder.state.value.loading)
    }

    @Test
    fun `retry after a failed first load loads the page`() {
        val first = CompletableDeferred<CollectionPage?>()
        val second = CompletableDeferred<CollectionPage?>()
        val deferreds = mutableListOf(first, second)
        val mockService = mock<CollectionService> {
            on { load(any()) } doSuspendableAnswer { deferreds.removeAt(0).await() }
        }
        val localHolder = CollectionStateHolder(mockService, actionService, scope)
        localHolder.onScreenEntered()
        first.complete(null)
        assertEquals(MessageKey.COLLECTION_LOAD_FAILED, localHolder.state.value.error)

        localHolder.onIntent(CollectionIntent.Retry)
        second.complete(page(pageItem(5)))
        assertNull(localHolder.state.value.error)
        assertEquals(listOf(5L), localHolder.state.value.items.map { it.titleId })
    }

    @Test
    fun `play intents are ordered and a stale outcome does not overwrite notice`() {
        val first = CompletableDeferred<CollectionPlayOutcome>()
        val second = CompletableDeferred<CollectionPlayOutcome>()
        val third = CompletableDeferred<CollectionPlayOutcome>()
        val outcomes = mutableListOf(first, second, third)
        val restarts = mutableListOf<Boolean>()
        val availability = MutableStateFlow(true)
        val mockAction = mock<CollectionActionService> {
            on { playbackAvailable } doReturn availability
            on { play(any(), any()) } doSuspendableAnswer { invocation ->
                restarts += invocation.getArgument<Boolean>(1)
                outcomes.removeAt(0).await()
            }
        }
        val localHolder = CollectionStateHolder(collectionService, mockAction, scope)
        val item = uiItem()

        localHolder.onIntent(CollectionIntent.Continue(item))
        localHolder.onIntent(CollectionIntent.WatchFromStart(item))
        assertEquals(listOf(false, true), restarts)
        second.complete(CollectionPlayOutcome.STARTED)
        first.complete(CollectionPlayOutcome.FAILED)
        assertNull(localHolder.state.value.notice)

        localHolder.onIntent(CollectionIntent.Continue(item))
        localHolder.onIntent(CollectionIntent.NoticeDismissed)
        third.complete(CollectionPlayOutcome.FAILED)
        assertNull(localHolder.state.value.notice)
        assertEquals(listOf(false, true, false), restarts)
    }

    @Test
    fun `delete failure keeps items and shows failure notice`() = runBlocking {
        val titleId = saveSeries("Show")
        val episodeIds = addEpisodes(titleId, count = 1)
        statuses.setStatus(titleId, TitleStatus.WATCHING, now = 100)
        watch("hash-show", "Show/S01E01.mkv", 1, episodeIds[0])
        holder.onScreenEntered()
        val item = holder.state.value.items.single()
        holder.onIntent(CollectionIntent.RemoveRequested(item))
        closeDatabase()

        holder.onIntent(CollectionIntent.RemoveConfirmed)

        assertEquals(MessageKey.COLLECTION_HISTORY_DELETE_FAILED, holder.state.value.notice)
        assertEquals(listOf(titleId), holder.state.value.items.map { it.titleId })
        assertNull(holder.state.value.pendingRemoval)
    }

    private class FakePlaybackPort : CollectionPlaybackPort {
        val availability = MutableStateFlow(true)
        val requests = mutableListOf<PlaybackRequest>()

        override val available: StateFlow<Boolean> = availability

        override fun play(request: PlaybackRequest) {
            requests += request
        }
    }
}
