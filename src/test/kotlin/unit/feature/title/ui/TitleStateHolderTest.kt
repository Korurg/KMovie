package com.github.korurg.unit.feature.title.ui

import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleCatalog
import com.github.korurg.feature.title.domain.TitleCatalogUpdate
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleLoadResult
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitleReleaseResponse
import com.github.korurg.feature.title.domain.TitleReloadResult
import com.github.korurg.feature.title.domain.TitleSearchOutcome
import com.github.korurg.feature.title.domain.TitleSearchQuery
import com.github.korurg.feature.title.domain.TitleWatchFailure
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.screen.TitleReleaseScenarioService
import com.github.korurg.feature.title.screen.TitleScreenScenarioService
import com.github.korurg.feature.title.ui.ReleaseFilters
import com.github.korurg.feature.title.ui.TitleStateHolder
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.status.TitleStatus
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The card is closed and reopened for another title; anything that belonged to the
 * previous one must not survive, or the new card opens with the old resume file and
 * the old notice.
 */
class TitleStateHolderTest {

    private val release = SearchResult(
        title = "Dune",
        size = 1_000,
        quality = VideoQuality.P1080,
        categories = emptyList(),
        audio = emptyList(),
        seasons = emptyList(),
        seeders = 10,
        peers = null,
        episodeCount = 0,
        avgEpisodeSeconds = null,
        totalSeconds = null,
        link = "magnet:?xt=urn:btih:${"a".repeat(40)}",
        tracker = "rutracker",
    )

    private fun target(name: String) = TitleOpenTarget.Release(
        name = name,
        originalName = null,
        year = 2021,
        type = MediaType.MOVIE,
    )

    private fun emptyLoad(catalogKey: String? = null) = TitleLoadResult(
        storedTitleId = null,
        card = null,
        episodes = TitleEpisodesModel.EMPTY,
        torrents = emptyList(),
        detailsError = null,
        catalogKey = catalogKey,
        catalog = TitleCatalog(),
        resumeFileIndex = 0,
    )

    private fun loaded(
        name: String,
        catalogKey: String?,
        status: TitleStatus? = null,
        favorite: Boolean = false,
    ): TitleLoadResult = TitleLoadResult(
        storedTitleId = 42,
        card = TitleCardModel(mediaType = MediaType.MOVIE, title = name),
        episodes = TitleEpisodesModel.EMPTY,
        torrents = emptyList(),
        detailsError = null,
        catalogKey = catalogKey,
        catalog = TitleCatalog(),
        resumeFileIndex = 0,
        status = status,
        favorite = favorite,
    )

    private fun screen(
        loadResult: suspend (TitleOpenTarget) -> TitleLoadResult = { emptyLoad() },
        searchOutcome: TitleSearchOutcome = TitleSearchOutcome.Success(
            response = TitleReleaseResponse(),
            responseSeason = null,
            evaluations = emptyMap(),
            bestKey = null,
        ),
        watchOutcome: TitleWatchOutcome = TitleWatchOutcome.Watching,
        setStatusResult: Boolean = true,
        setFavoriteResult: Boolean = true,
    ): Fixture {
        val updates = MutableSharedFlow<TitleCatalogUpdate>(extraBufferCapacity = 4)
        val activePlayback = MutableStateFlow<PlaybackRequest?>(null)
        val adding = MutableStateFlow<Set<String>>(emptySet())
        val screen = mock<TitleScreenScenarioService> {
            on { this.activePlayback } doReturn activePlayback
            on { this.adding } doReturn adding
            on { this.catalogUpdates } doReturn updates
            on { load(any()) } doSuspendableAnswer { invocation -> loadResult(invocation.getArgument(0)) }
            on { reload(any(), any(), anyOrNull(), any()) } doReturn TitleReloadResult(
                TitleEpisodesModel.EMPTY,
                emptyList(),
            )
            on { setStatus(any(), any()) } doReturn setStatusResult
            on { setFavorite(any(), any()) } doReturn setFavoriteResult
        }
        val releaseScenario = mock<TitleReleaseScenarioService> {
            on { search(any()) } doReturn searchOutcome
            on { watch(any(), anyOrNull(), anyOrNull(), any(), anyOrNull()) } doReturn watchOutcome
            on { watchEpisode(any(), anyOrNull(), any(), any(), anyOrNull()) } doReturn watchOutcome
            on { playEpisode(any(), any(), any()) } doReturn watchOutcome
        }
        return Fixture(screen = screen, releaseScenario = releaseScenario, updates = updates)
    }

    private fun Fixture.holder(): TitleStateHolder =
        TitleStateHolder(screen, releaseScenario, CoroutineScope(testUnconfinedDispatcher()))

    private class Fixture(
        val screen: TitleScreenScenarioService,
        val releaseScenario: TitleReleaseScenarioService,
        val updates: MutableSharedFlow<TitleCatalogUpdate>,
    )

    private fun episodeRelease(title: String, seasons: List<Int> = listOf(1)) = SearchResult(
        title = title,
        size = 1_000,
        quality = VideoQuality.P1080,
        categories = listOf("5000"),
        audio = emptyList(),
        seasons = seasons,
        seeders = 10,
        peers = 1,
        episodeCount = 1,
        avgEpisodeSeconds = null,
        totalSeconds = null,
        magnetUri = "magnet:show-$title",
    )

    private fun episodeRow(season: Int = 1, episode: Int = 1, filePath: String? = null) = TitleEpisodeRow(
        ref = EpisodeRef(season = season, episode = episode),
        name = null,
        airDate = null,
        runtimeMinutes = null,
        stillPath = null,
        filePath = filePath,
        fileIndex = 0,
        torrentHash = null,
        progress = null,
    )

    private fun seriesLoad() = TitleLoadResult(
        storedTitleId = 42,
        card = TitleCardModel(mediaType = MediaType.TV, title = "Show"),
        episodes = TitleEpisodesModel.EMPTY,
        torrents = emptyList(),
        detailsError = null,
        catalogKey = null,
        catalog = TitleCatalog(),
        resumeFileIndex = 0,
    )

    private fun searchOutcome(items: List<SearchResult>) = TitleSearchOutcome.Success(
        response = TitleReleaseResponse(items = items),
        responseSeason = 1,
        evaluations = emptyMap(),
        bestKey = null,
    )

    @Test
    fun `opening a title marks details loading before the load coroutine starts`() {
        val queue = ArrayDeque<Runnable>()
        val dispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                queue.addLast(block)
            }
        }
        val fixture = screen(loadResult = { loaded("Dune", null) })
        val state = TitleStateHolder(fixture.screen, fixture.releaseScenario, CoroutineScope(dispatcher))

        state.onOpen(target("Dune"))

        assertTrue(state.state.value.detailsLoading)
        assertNull(state.state.value.card)
        while (queue.isNotEmpty()) queue.removeFirst().run()
        assertFalse(state.state.value.detailsLoading)
        assertEquals("Dune", state.state.value.card?.title)
    }

    @Test
    fun `reset clears the stored id, the resume file and the notice`() {
        val fixture = screen(
            loadResult = {
                TitleLoadResult(
                    storedTitleId = 42,
                    card = TitleCardModel(
                        mediaType = MediaType.MOVIE,
                        title = "Dune",
                        resumeFile = TitleCardModel.ResumeFile("abc", "Dune.mkv", "Dune.mkv"),
                    ),
                    episodes = TitleEpisodesModel.EMPTY,
                    torrents = emptyList(),
                    detailsError = null,
                    catalogKey = null,
                    catalog = TitleCatalog(),
                    resumeFileIndex = 7,
                )
            },
        )
        val state = fixture.holder()
        state.onOpen(target("Dune"))
        state.onWatch(release)
        assertEquals(42L, state.state.value.storedTitleId)
        assertEquals(7, state.state.value.resumeFileIndex)
        assertEquals(MessageKey.WATCHING, state.state.value.notice)

        state.onOpen(null)

        assertNull(state.state.value.target)
        assertNull(state.state.value.storedTitleId)
        assertEquals(0, state.state.value.resumeFileIndex)
        assertNull(state.state.value.notice)
    }

    @Test
    fun `reset keeps the user's filters`() {
        val state = screen().holder()
        state.onOpen(target("Dune"))
        state.onFilterChange(
            ReleaseFilters(
                category = "2000",
                quality = VideoQuality.P1080,
            ),
        )

        state.onOpen(null)

        assertEquals("2000", state.state.value.category)
        assertEquals(VideoQuality.P1080, state.state.value.quality)
    }

    @Test
    fun `opening another title starts from a clean card`() {
        val fixture = screen(
            loadResult = { target ->
                if (target is TitleOpenTarget.Release && target.name == "Dune") {
                    TitleLoadResult(
                        storedTitleId = 1,
                        card = TitleCardModel(
                            mediaType = MediaType.MOVIE,
                            title = "Dune",
                            resumeFile = TitleCardModel.ResumeFile("abc", "Dune.mkv", "Dune.mkv"),
                        ),
                        episodes = TitleEpisodesModel.EMPTY,
                        torrents = emptyList(),
                        detailsError = null,
                        catalogKey = null,
                        catalog = TitleCatalog(),
                        resumeFileIndex = 3,
                    )
                } else {
                    emptyLoad()
                }
            },
        )
        val state = fixture.holder()
        state.onOpen(target("Dune"))
        state.onWatch(release)
        assertEquals(MessageKey.WATCHING, state.state.value.notice)

        state.onOpen(target("Arrival"))

        assertEquals("Arrival", (state.state.value.target as TitleOpenTarget.Release).name)
        assertNull(state.state.value.storedTitleId)
        assertEquals(0, state.state.value.resumeFileIndex)
        assertNull(state.state.value.notice)
    }

    @Test
    fun `background catalog update reloads the open card`() {
        var calls = 0
        val fixture = screen(
            loadResult = { _ ->
                calls++
                loaded(if (calls == 1) "Dune" else "Dune 2", "movie:1")
            },
        )
        val state = fixture.holder()
        state.onOpen(target("Dune"))

        runBlocking { fixture.updates.emit(TitleCatalogUpdate("movie:1")) }

        assertEquals("Dune 2", state.state.value.card?.title)
        assertEquals(2, calls)
    }

    @Test
    fun `an update for a previous title is ignored after switching or closing`() {
        var calls = 0
        val fixture = screen(
            loadResult = { target ->
                calls++
                val name = (target as TitleOpenTarget.Release).name
                loaded(name, if (name == "Dune") "movie:1" else "movie:2")
            },
        )
        val state = fixture.holder()
        state.onOpen(target("Dune"))
        state.onOpen(target("Arrival"))

        runBlocking { fixture.updates.emit(TitleCatalogUpdate("movie:1")) }
        assertEquals("Arrival", state.state.value.card?.title)
        assertEquals(2, calls)

        state.onOpen(null)
        runBlocking { fixture.updates.emit(TitleCatalogUpdate("movie:2")) }
        assertNull(state.state.value.card)
        assertEquals(2, calls)
    }

    @Test
    fun `a refresh started before switching titles is cancelled`() {
        var calls = 0
        val gate = CompletableDeferred<Unit>()
        val fixture = screen(
            loadResult = { target ->
                calls++
                if (calls == 2) {
                    gate.await()
                    loaded("Stale Dune", "movie:1")
                } else {
                    loaded((target as TitleOpenTarget.Release).name, if (calls == 1) "movie:1" else "movie:2")
                }
            },
        )
        val state = fixture.holder()
        state.onOpen(target("Dune"))

        runBlocking { fixture.updates.emit(TitleCatalogUpdate("movie:1")) }
        state.onOpen(target("Arrival"))
        gate.complete(Unit)

        assertEquals("Arrival", state.state.value.card?.title)
        assertEquals(3, calls)
    }

    @Test
    fun `loaded status and favorite reach the card state`() {
        val fixture = screen(loadResult = { loaded("Dune", null, TitleStatus.PLANNED, favorite = true) })
        val state = fixture.holder()

        state.onOpen(target("Dune"))

        assertEquals(TitleStatus.PLANNED, state.state.value.status)
        assertEquals(true, state.state.value.favorite)
    }

    @Test
    fun `choosing a status saves it and updates the card`() {
        val fixture = screen(loadResult = { loaded("Dune", null, status = TitleStatus.PLANNED) })
        val state = fixture.holder()
        state.onOpen(target("Dune"))

        state.onStatusSelected(TitleStatus.WATCHED)

        assertEquals(TitleStatus.WATCHED, state.state.value.status)
        assertNull(state.state.value.notice)
    }

    @Test
    fun `failed status save keeps the old status and shows a notice`() {
        val fixture = screen(
            loadResult = { loaded("Dune", null, status = TitleStatus.PLANNED) },
            setStatusResult = false,
        )
        val state = fixture.holder()
        state.onOpen(target("Dune"))

        state.onStatusSelected(TitleStatus.DROPPED)

        assertEquals(TitleStatus.PLANNED, state.state.value.status)
        assertEquals(MessageKey.COLLECTION_STATUS_SAVE_FAILED, state.state.value.notice)
    }

    @Test
    fun `favorite toggle updates the mark and a failure shows a notice`() {
        val success = screen(loadResult = { loaded("Dune", null, favorite = false) })
        val state = success.holder()
        state.onOpen(target("Dune"))

        state.onFavoriteToggle()

        assertEquals(true, state.state.value.favorite)
        assertNull(state.state.value.notice)

        val failure = screen(
            loadResult = { loaded("Dune", null, favorite = true) },
            setFavoriteResult = false,
        )
        val failedState = failure.holder()
        failedState.onOpen(target("Dune"))

        failedState.onFavoriteToggle()

        assertEquals(true, failedState.state.value.favorite)
        assertEquals(MessageKey.COLLECTION_FAVORITE_SAVE_FAILED, failedState.state.value.notice)
    }

    @Test
    fun `a failed background reload keeps the open card`() {
        var calls = 0
        val fixture = screen(
            loadResult = { _ ->
                calls++
                if (calls == 1) loaded("Dune", "movie:1") else error("database unavailable")
            },
        )
        val state = fixture.holder()
        state.onOpen(target("Dune"))

        runBlocking { fixture.updates.emit(TitleCatalogUpdate("movie:1")) }

        assertEquals("Dune", state.state.value.card?.title)
        assertNull(state.state.value.detailsError)
        assertEquals(2, calls)
    }

    @Test
    fun `playing a downloaded episode plays its file`() {
        val fixture = screen(loadResult = { seriesLoad() })
        val state = fixture.holder()
        state.onOpen(target("Show"))
        val row = episodeRow(filePath = "Show/S01E01.mkv")

        state.onPlayEpisode(row)

        runBlocking {
            verify(fixture.releaseScenario).playEpisode(eq(42L), eq(row), any())
            verify(fixture.releaseScenario, never()).watchEpisode(any(), anyOrNull(), any(), any(), anyOrNull())
        }
    }

    @Test
    fun `playing an episode without a file starts the matching release exactly`() {
        val row = episodeRow(episode = 2)
        val matching = episodeRelease("Show S01E02")
        val fixture = screen(
            loadResult = { seriesLoad() },
            searchOutcome = searchOutcome(listOf(matching)),
        )
        val state = fixture.holder()
        state.onOpen(target("Show"))

        state.onPlayEpisode(row)

        runBlocking {
            verify(fixture.releaseScenario).watchEpisode(
                eq(matching.key),
                eq(42L),
                eq(row.ref),
                any(),
                eq(row.ref.season),
            )
        }
        assertEquals(MessageKey.WATCHING, state.state.value.notice)
        runBlocking { verify(fixture.releaseScenario, never()).playEpisode(any(), any(), any()) }
    }

    @Test
    fun `an episode failure shows its mapped notice`() {
        val row = episodeRow(episode = 4)
        val fixture = screen(
            loadResult = { seriesLoad() },
            searchOutcome = searchOutcome(listOf(episodeRelease("Show S01E04"))),
            watchOutcome = TitleWatchOutcome.Failed(TitleWatchFailure.EPISODE_NOT_FOUND),
        )
        val state = fixture.holder()
        state.onOpen(target("Show"))

        state.onPlayEpisode(row)

        assertEquals(MessageKey.EPISODE_NOT_IN_RELEASE, state.state.value.notice)
    }

    @Test
    fun `an episode without a suitable release starts nothing`() {
        val fixture = screen(
            loadResult = { seriesLoad() },
            searchOutcome = searchOutcome(emptyList()),
        )
        val state = fixture.holder()
        state.onOpen(target("Show"))

        state.onPlayEpisode(episodeRow(episode = 2))

        runBlocking {
            verify(fixture.releaseScenario, never()).playEpisode(any(), any(), any())
            verify(fixture.releaseScenario, never()).watchEpisode(any(), anyOrNull(), any(), any(), anyOrNull())
        }
    }

    @Test
    fun `selecting another season searches releases for that season`() {
        val fixture = screen(loadResult = { seriesLoad() })
        val state = fixture.holder()
        state.onOpen(target("Show"))

        state.onSeasonSelected(2)

        assertEquals(2, state.state.value.selectedSeason)
        assertEquals(2, state.state.value.season)
        val queries = argumentCaptor<TitleSearchQuery>()
        runBlocking {
            verify(fixture.releaseScenario, atLeastOnce()).search(queries.capture())
        }
        assertEquals(2, queries.lastValue.season)
    }

    @Test
    fun `selecting another season keeps a pinned season filter`() {
        val fixture = screen(loadResult = { seriesLoad() })
        val state = fixture.holder()
        state.onOpen(target("Show"))
        state.onFilterChange(ReleaseFilters(season = 1))

        state.onSeasonSelected(2)

        assertEquals(2, state.state.value.selectedSeason)
        assertEquals(1, state.state.value.season)
        runBlocking { verify(fixture.releaseScenario, times(2)).search(any()) }
    }
}
