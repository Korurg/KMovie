package com.github.korurg.integration.feature.collection

import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.application.ReleaseSaveRequest
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleSaveRequest
import com.github.korurg.database.domain.application.TitleTranslation
import com.github.korurg.database.domain.application.TorrentSaveRequest
import com.github.korurg.database.domain.application.WatchPositionUpdate
import com.github.korurg.database.domain.application.WatchStartRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslation
import com.github.korurg.feature.collection.CollectionService
import com.github.korurg.feature.collection.catalog.CollectionCatalogService
import com.github.korurg.feature.collection.domain.CollectionQuery
import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.feature.collection.domain.CollectionSort
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.integration.database.EpisodeDatabaseFixture
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The collection read service against the real changelog: manual statuses without
 * history, legacy history backfill, episode grouping, search, date order, paging
 * and section counts from the local database alone.
 */
class CollectionServiceTest : EpisodeDatabaseFixture() {

    private var nextId = 900L
    private val scope = CoroutineScope(SupervisorJob() + testUnconfinedDispatcher())
    private val playback = RecordingPlayback()
    private val torrServerState = MutableStateFlow<TorrServerState>(TorrServerState.Running("1.0", true))
    private val torrServer = torrServerService(torrServerState)
    private val collectionService = CollectionService(
        catalog = CollectionCatalogService(
            statuses = statuses,
            titles = titles,
            links = links,
            progress = progress,
            collection = collection,
            history = playbackHistory,
        ),
        playback = playback.service,
        torrServer = torrServer,
        scope = scope,
        language = { Language.RU },
    )

    @AfterTest
    fun stopScope() {
        scope.cancel()
    }

    private fun saveMovie(name: String, year: Int? = 2024, posterPath: String? = "/poster.jpg"): Long {
        val request = TitleSaveRequest(
            MediaType.MOVIE,
            nextId++,
            TitleTranslation(Language.RU, name, null, null),
            posterPath,
            null,
            year,
            null,
        )
        return titles.saveTitle(request).id
    }

    private fun saveSeries(name: String, tmdbStatus: String, numberOfEpisodes: Int? = null): Long {
        val tmdbId = nextId++
        val translation = TitleTranslation(Language.RU, name, null, null)
        val title = titles.saveTitle(TitleSaveRequest(MediaType.TV, tmdbId, translation, "/show.jpg", null, 2020, null))
        tmdbTitles.saveTitle(
            TmdbTitleSaveRequest(
                mediaType = MediaType.TV,
                tmdbId = tmdbId,
                translation = TmdbTitleTranslation(Language.RU, name),
                status = tmdbStatus,
                numberOfEpisodes = numberOfEpisodes,
            ),
        )
        return title.id
    }

    private fun saveEpisodes(titleId: Long, count: Int): List<Long> =
        episodes.saveEpisodes(titleId, (1..count).map { EpisodeKey(season = 1, episode = it) }).map { it.id }

    private fun linkTorrent(hash: String, title: TitleRecord) {
        val release = releases.saveRelease(
            ReleaseSaveRequest("release-$hash", "Release", null, null, null, null, null, null, null, null),
        )
        val torrent = releases.saveTorrent(TorrentSaveRequest(hash = hash, title = "Torrent"))
        releases.link(release, torrent)
        links.linkRelease(title, release)
    }

    private fun watch(hash: String, path: String, index: Int = 1, episodeId: Long? = null) {
        progress.markWatched(WatchStartRequest(hash, path, index, episodeId = episodeId))
    }

    private fun progressAt(update: WatchPositionUpdate) {
        progress.savePosition(update)
    }

    @Test
    fun `manual statuses without history show in their sections and favourite in addition`() = runBlocking {
        val planned = saveMovie("Дюна", year = 2021, posterPath = "/dune.jpg")
        val watched = saveMovie("Матрица")
        val awaiting = saveMovie("Интерстеллар")
        statuses.setStatus(planned, TitleStatus.PLANNED, now = 300)
        statuses.setFavorite(planned, true, now = 350)
        statuses.setStatus(watched, TitleStatus.WATCHED, now = 400)
        statuses.setStatus(awaiting, TitleStatus.AWAITING, now = 500)

        val page = collectionService.load(CollectionQuery(section = CollectionSection.PLANNED))!!
        val item = page.items.single()
        assertEquals(1, page.total)
        assertEquals(planned, item.titleId)
        assertEquals("Дюна", item.name)
        assertEquals(MediaType.MOVIE, item.mediaType)
        assertEquals(2021, item.releaseYear)
        assertEquals("/dune.jpg", item.posterPath)
        assertEquals(TitleStatus.PLANNED, item.status)
        assertTrue(item.favorite)
        assertEquals(0, item.watchCount)
        assertEquals(350, item.lastActivityAt)
        assertNull(item.resumeTorrentHash)
        assertEquals(
            mapOf(
                CollectionSection.WATCHING to 0,
                CollectionSection.WATCHED to 1,
                CollectionSection.AWAITING to 1,
                CollectionSection.PLANNED to 1,
                CollectionSection.DROPPED to 0,
                CollectionSection.POSTPONED to 0,
                CollectionSection.FAVORITE to 1,
            ),
            page.counts,
        )
        val favorite = collectionService.load(CollectionQuery(section = CollectionSection.FAVORITE))!!
        assertEquals(listOf(planned), favorite.items.map { it.titleId })
        assertEquals(TitleStatus.PLANNED, favorite.items.single().status)
        assertEquals(
            listOf(watched),
            collectionService.load(CollectionQuery(section = CollectionSection.WATCHED))!!.items.map { it.titleId },
        )
        assertEquals(
            listOf(awaiting),
            collectionService.load(CollectionQuery(section = CollectionSection.AWAITING))!!.items.map { it.titleId },
        )
    }

    @Test
    fun `episodes of a series group under one title with latest progress and counts`() = runBlocking {
        val seriesId = saveSeries("Шоу", tmdbStatus = "Returning Series", numberOfEpisodes = 3)
        val episodeIds = saveEpisodes(seriesId, count = 2)
        watch("hash-show", "Show/S01E01.mkv", 1, episodeIds[0])
        progressAt(WatchPositionUpdate("hash-show", "Show/S01E01.mkv", 1, 90, 100, true, episodeIds[0]))
        delay(3)
        watch("hash-show", "Show/S01E02.mkv", 2, episodeIds[1])
        progressAt(WatchPositionUpdate("hash-show", "Show/S01E02.mkv", 2, 30, 100, false, episodeIds[1]))

        val page = collectionService.load(CollectionQuery(section = CollectionSection.WATCHING))!!

        assertEquals(1, page.total)
        val item = page.items.single()
        assertEquals(seriesId, item.titleId)
        assertEquals("Шоу", item.name)
        assertEquals(MediaType.TV, item.mediaType)
        assertEquals("/show.jpg", item.posterPath)
        assertEquals(TitleStatus.WATCHING, item.status)
        assertEquals(1, item.watchedEpisodes)
        assertEquals(3, item.totalEpisodes)
        assertEquals(1, item.lastSeasonNumber)
        assertEquals(2, item.lastEpisodeNumber)
        assertEquals(30, item.positionSeconds)
        assertEquals(100, item.durationSeconds)
        assertEquals(2, item.watchCount)
        assertEquals("hash-show", item.resumeTorrentHash)
        assertEquals("Show/S01E02.mkv", item.resumeFilePath)
        assertEquals(2, item.resumeFileIndex)
        assertFalse(item.resumeFinished)
        assertEquals(TitleStatus.WATCHING, statuses.find(seriesId)?.status)
    }

    @Test
    fun `legacy history receives its initial status once and keeps a later manual status`() = runBlocking {
        val ongoing = saveSeries("Онгоинг", "Returning Series", numberOfEpisodes = 2)
        val ongoingEpisodes = saveEpisodes(ongoing, count = 2)
        progressAt(WatchPositionUpdate("hash-ongoing", "Ongoing/S01E01.mkv", 1, 100, 100, true, ongoingEpisodes[0]))
        progressAt(WatchPositionUpdate("hash-ongoing", "Ongoing/S01E02.mkv", 2, 100, 100, true, ongoingEpisodes[1]))
        val ended = saveSeries("Завершённый", "Ended", numberOfEpisodes = 2)
        val endedEpisodes = saveEpisodes(ended, count = 2)
        progressAt(WatchPositionUpdate("hash-ended", "Ended/S01E01.mkv", 1, 100, 100, true, endedEpisodes[0]))
        progressAt(WatchPositionUpdate("hash-ended", "Ended/S01E02.mkv", 2, 100, 100, true, endedEpisodes[1]))

        val awaiting = collectionService.load(CollectionQuery(section = CollectionSection.AWAITING))!!
        assertEquals(listOf(ongoing), awaiting.items.map { it.titleId })
        assertEquals(TitleStatus.AWAITING, statuses.find(ongoing)?.status)
        assertEquals(TitleStatus.WATCHED, statuses.find(ended)?.status)
        assertEquals(
            listOf(ended),
            collectionService.load(CollectionQuery(section = CollectionSection.WATCHED))!!.items.map { it.titleId },
        )

        statuses.setStatus(ongoing, TitleStatus.WATCHED, now = 123)
        val reloaded = collectionService.load(CollectionQuery(section = CollectionSection.WATCHED))!!

        assertEquals(TitleStatus.WATCHED, statuses.find(ongoing)?.status)
        assertEquals(123, statuses.find(ongoing)?.updatedAt)
        assertEquals(setOf(ongoing, ended), reloaded.items.map { it.titleId }.toSet())
        assertTrue(collectionService.load(CollectionQuery(section = CollectionSection.AWAITING))!!.items.isEmpty())
    }

    @Test
    fun `movie history found through a release link backfills status and keeps favourite`() = runBlocking {
        val unfinished = titles.saveReleaseTitle(MediaType.MOVIE, "Фильм", 2010)
        linkTorrent("hash-unfinished", unfinished)
        statuses.setFavorite(unfinished.id, true, now = 50)
        watch("hash-unfinished", "Film.mkv")
        progressAt(WatchPositionUpdate("hash-unfinished", "Film.mkv", 1, 60, 300, false))
        val finished = titles.saveReleaseTitle(MediaType.MOVIE, "Второй", 2012)
        linkTorrent("hash-finished", finished)
        watch("hash-finished", "Second.mkv")
        progressAt(WatchPositionUpdate("hash-finished", "Second.mkv", 1, 300, 300, true))

        val item = collectionService.load(CollectionQuery(section = CollectionSection.WATCHING))!!.items.single()
        assertEquals(unfinished.id, item.titleId)
        assertEquals("Фильм", item.name)
        assertEquals(2010, item.releaseYear)
        assertEquals(TitleStatus.WATCHING, item.status)
        assertTrue(item.favorite)
        assertEquals("hash-unfinished", item.resumeTorrentHash)
        assertEquals("Film.mkv", item.resumeFilePath)
        assertEquals(1, item.watchCount)
        val stored = statuses.find(unfinished.id)!!
        assertEquals(TitleStatus.WATCHING, stored.status)
        assertTrue(stored.favorite)
        val watched = collectionService.load(CollectionQuery(section = CollectionSection.WATCHED))!!
        assertEquals(listOf(finished.id), watched.items.map { it.titleId })
        assertEquals(TitleStatus.WATCHED, watched.items.single().status)
        assertTrue(watched.items.single().resumeFinished)
        assertEquals(
            listOf(unfinished.id),
            collectionService.load(CollectionQuery(section = CollectionSection.FAVORITE))!!.items.map { it.titleId },
        )
    }

    @Test
    fun `search and date order filter a section while counts stay whole`() = runBlocking {
        val dune = saveMovie("Дюна")
        val matrix = saveMovie("Матрица")
        val duneTwo = saveMovie("Дюна: Часть вторая")
        statuses.setStatus(dune, TitleStatus.PLANNED, now = 300)
        statuses.setStatus(matrix, TitleStatus.PLANNED, now = 100)
        statuses.setStatus(duneTwo, TitleStatus.PLANNED, now = 200)

        val newest = collectionService.load(CollectionQuery(section = CollectionSection.PLANNED))!!
        assertEquals(listOf(dune, duneTwo, matrix), newest.items.map { it.titleId })
        val oldest = collectionService.load(
            CollectionQuery(section = CollectionSection.PLANNED, sort = CollectionSort.OLDEST),
        )!!
        assertEquals(listOf(matrix, duneTwo, dune), oldest.items.map { it.titleId })

        val found = collectionService.load(CollectionQuery(section = CollectionSection.PLANNED, query = " дюн "))!!
        assertEquals(listOf(dune, duneTwo), found.items.map { it.titleId })
        assertEquals(2, found.total)
        assertEquals(3, found.counts[CollectionSection.PLANNED])
        val none = collectionService.load(CollectionQuery(section = CollectionSection.PLANNED, query = "нет"))!!
        assertTrue(none.items.isEmpty())
        assertEquals(
            listOf(dune, duneTwo),
            collectionService.load(CollectionQuery(section = CollectionSection.PLANNED, query = "ДЮНА"))!!
                .items.map { it.titleId },
        )
    }

    @Test
    fun `limit and offset return slices with hasMore`() = runBlocking {
        val first = saveMovie("Первый")
        val second = saveMovie("Второй")
        val third = saveMovie("Третий")
        statuses.setStatus(first, TitleStatus.PLANNED, now = 100)
        statuses.setStatus(second, TitleStatus.PLANNED, now = 200)
        statuses.setStatus(third, TitleStatus.PLANNED, now = 300)

        val page = collectionService.load(CollectionQuery(section = CollectionSection.PLANNED, limit = 2))!!
        assertEquals(listOf(third, second), page.items.map { it.titleId })
        assertEquals(3, page.total)
        assertTrue(page.hasMore)

        val tail = collectionService.load(CollectionQuery(section = CollectionSection.PLANNED, limit = 2, offset = 2))!!
        assertEquals(listOf(first), tail.items.map { it.titleId })
        assertEquals(3, tail.total)
        assertFalse(tail.hasMore)
    }

    @Test
    fun `a series without stored episodes settles by its history rows`() = runBlocking {
        val finished = saveSeries("Без серий", "Ended")
        linkTorrent("hash-finished-series", titles.titleById(finished)!!)
        progressAt(WatchPositionUpdate("hash-finished-series", "Serie.mkv", 1, 100, 100, true))
        val started = saveSeries("Начатый без серий", "Returning Series")
        linkTorrent("hash-started-series", titles.titleById(started)!!)
        progressAt(WatchPositionUpdate("hash-started-series", "Started.mkv", 1, 50, 100, false))

        val watched = collectionService.load(CollectionQuery(section = CollectionSection.WATCHED))!!
        assertEquals(listOf(finished), watched.items.map { it.titleId })
        val watching = collectionService.load(CollectionQuery(section = CollectionSection.WATCHING))!!
        assertEquals(listOf(started), watching.items.map { it.titleId })
    }

    @Test
    fun `a zero TMDB episode count falls back to stored episodes`() = runBlocking {
        val seriesId = saveSeries("Ноль", "Returning Series", numberOfEpisodes = 0)
        val episodeIds = saveEpisodes(seriesId, count = 2)
        watch("hash-zero", "Zero/S01E01.mkv", 1, episodeIds[0])

        val item = collectionService.load(CollectionQuery(section = CollectionSection.WATCHING))!!.items.single()

        assertEquals(2, item.totalEpisodes)
        assertEquals(0, item.watchedEpisodes)
    }

    @Test
    fun `a database failure returns no page`() = runBlocking {
        closeDatabase()

        assertNull(collectionService.load(CollectionQuery()))
    }

    @Test
    fun `cancellation is not swallowed by load`() {
        val cancellingDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable): Unit =
                throw CancellationException("cancelled")
        }
        val service = CollectionService(
            catalog = CollectionCatalogService(
                statuses = statuses,
                titles = titles,
                links = links,
                progress = progress,
                collection = collection,
                history = playbackHistory,
            ),
            playback = playback.service,
            torrServer = torrServer,
            scope = scope,
            language = { Language.RU },
            ioDispatcher = cancellingDispatcher,
        )

        assertFailsWith<CancellationException> {
            runBlocking { service.load(CollectionQuery()) }
        }
    }
}
