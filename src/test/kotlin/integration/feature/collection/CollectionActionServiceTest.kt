package com.github.korurg.integration.feature.collection

import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.application.WatchStartRequest
import com.github.korurg.feature.collection.CollectionActionService
import com.github.korurg.feature.collection.CollectionBackfillService
import com.github.korurg.feature.collection.CollectionHistoryService
import com.github.korurg.feature.collection.CollectionItemService
import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.collection.domain.CollectionPlayOutcome
import com.github.korurg.feature.collection.domain.CollectionPlaybackPort
import com.github.korurg.feature.collection.domain.CollectionQuery
import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.integration.database.EpisodeDatabaseFixture
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.status.TitleStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Collection playback and history actions against the real database: the fake
 * playback port receives resume/restart requests with the title id, unavailable
 * TorrServer forbids playback without breaking reading, and deleting history clears
 * only progress while status and favourite stay.
 */
class CollectionActionServiceTest : EpisodeDatabaseFixture() {

    private val playback = FakePlaybackPort()
    private val actionService = CollectionActionService(
        historyService = CollectionHistoryService(titles, links, releases, progress),
        progress = progress,
        playbackPort = playback,
    )
    private val collectionService = CollectionService(
        historyService = CollectionHistoryService(titles, links, releases, progress),
        backfillService = CollectionBackfillService(statuses, titles, collection),
        itemService = CollectionItemService(titles, links, collection, language = { Language.RU }),
    )

    private fun saveSeries(name: String): Long = titles.saveReleaseTitle(MediaType.TV, name, 2020).id

    private fun addEpisodes(titleId: Long, count: Int): List<Long> =
        episodes.saveEpisodes(titleId, (1..count).map { EpisodeKey(season = 1, episode = it) }).map { it.id }

    private fun watch(hash: String, path: String, index: Int, episodeId: Long) {
        progress.markWatched(WatchStartRequest(hash, path, index, episodeId = episodeId))
    }

    @Test
    fun `resume and restart pass the latest history file and title id to playback`() = runBlocking {
        val titleId = saveSeries("Шоу")
        val episodeIds = addEpisodes(titleId, count = 2)
        watch("hash-show", "Show/S01E01.mkv", 1, episodeIds[0])
        delay(3)
        watch("hash-show", "Show/S01E02.mkv", 2, episodeIds[1])

        assertEquals(CollectionPlayOutcome.STARTED, actionService.play(titleId))
        assertEquals(CollectionPlayOutcome.STARTED, actionService.play(titleId, restartFromBeginning = true))

        assertEquals(2, playback.requests.size)
        val resume = playback.requests[0]
        assertEquals("hash-show", resume.torrentHash)
        assertEquals("Show/S01E02.mkv", resume.filePath)
        assertEquals(2, resume.fileIndex)
        assertEquals(titleId, resume.titleId)
        val fallback = assertNotNull(resume.fallbackFile)
        assertEquals(2, fallback.id)
        assertEquals("Show/S01E02.mkv", fallback.path)
        assertFalse(resume.restartFromBeginning)
        assertTrue(playback.requests[1].restartFromBeginning)
    }

    @Test
    fun `playing a title without history returns no history`() = runBlocking {
        val titleId = saveSeries("Шоу")

        assertEquals(CollectionPlayOutcome.NO_HISTORY, actionService.play(titleId))
        assertTrue(playback.requests.isEmpty())
    }

    @Test
    fun `a playback port failure returns failed`() = runBlocking {
        val titleId = saveSeries("Шоу")
        val episodeIds = addEpisodes(titleId, count = 1)
        watch("hash-show", "Show/S01E01.mkv", 1, episodeIds[0])
        playback.failure = IllegalStateException("player failed")

        assertEquals(CollectionPlayOutcome.FAILED, actionService.play(titleId))
    }

    @Test
    fun `database failure during play and delete returns failed outcomes`() = runBlocking {
        closeDatabase()

        assertEquals(CollectionPlayOutcome.FAILED, actionService.play(1L))
        assertTrue(actionService.deleteHistory(1L).isFailure)
        assertTrue(playback.requests.isEmpty())
    }

    @Test
    fun `unavailable TorrServer forbids playback while collection reading works`() = runBlocking {
        val titleId = saveSeries("Шоу")
        val episodeIds = addEpisodes(titleId, count = 1)
        statuses.setStatus(titleId, TitleStatus.WATCHING, now = 100)
        watch("hash-show", "Show/S01E01.mkv", 1, episodeIds[0])
        playback.availability.value = false

        assertFalse(actionService.playbackAvailable.value)
        assertEquals(CollectionPlayOutcome.UNAVAILABLE, actionService.play(titleId))
        assertTrue(playback.requests.isEmpty())

        val page = collectionService.load(CollectionQuery(section = CollectionSection.WATCHING))!!
        assertEquals(listOf(titleId), page.items.map { it.titleId })
    }

    @Test
    fun `deleting history removes only progress and keeps status and favourite`() = runBlocking {
        val titleId = saveSeries("Шоу")
        val episodeIds = addEpisodes(titleId, count = 2)
        statuses.setStatus(titleId, TitleStatus.WATCHING, now = 100)
        statuses.setFavorite(titleId, true, now = 150)
        watch("hash-show", "Show/S01E01.mkv", 1, episodeIds[0])
        watch("hash-show", "Show/S01E02.mkv", 2, episodeIds[1])
        val otherId = saveSeries("Другое")
        val otherEpisodes = addEpisodes(otherId, count = 1)
        watch("hash-other", "Other/S01E01.mkv", 1, otherEpisodes[0])

        assertTrue(actionService.deleteHistory(titleId).isSuccess)

        assertEquals(listOf("hash-other"), progress.history().map { it.torrentHash })
        assertEquals(TitleStatus.WATCHING, statuses.find(titleId)?.status)
        assertTrue(statuses.find(titleId)?.favorite == true)
        val page = collectionService.load(CollectionQuery(section = CollectionSection.WATCHING))!!
        val item = page.items.single { it.titleId == titleId }
        assertEquals(TitleStatus.WATCHING, item.status)
        assertTrue(item.favorite)
        assertNull(item.resumeTorrentHash)
        assertEquals(0, item.watchCount)
        assertEquals("hash-other", page.items.single { it.titleId == otherId }.resumeTorrentHash)
    }

    private class FakePlaybackPort : CollectionPlaybackPort {
        val availability = MutableStateFlow(true)
        val requests = mutableListOf<PlaybackRequest>()
        var failure: Throwable? = null

        override val available: StateFlow<Boolean> = availability

        override fun play(request: PlaybackRequest) {
            failure?.let { throw it }
            requests += request
        }
    }
}
