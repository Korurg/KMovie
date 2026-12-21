package com.github.korurg.unit.feature.title.ui

import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleCatalog
import com.github.korurg.feature.title.domain.TitleCatalogUpdate
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleLoadResult
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitleRelease
import com.github.korurg.feature.title.domain.TitleReleaseResponse
import com.github.korurg.feature.title.domain.TitleReloadResult
import com.github.korurg.feature.title.domain.TitleSearchOutcome
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.screen.TitleScreenScenarioService
import com.github.korurg.feature.title.ui.ReleaseFilters
import com.github.korurg.feature.title.ui.TitleStateHolder
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The card is closed and reopened for another title; anything that belonged to the
 * previous one must not survive, or the new card opens with the old resume file and
 * the old notice.
 */
class TitleStateHolderTest {

    private val release = TitleRelease(
        key = "release",
        title = "Dune",
        size = 1_000,
        quality = VideoQuality.P1080,
        tracker = "rutracker",
        seeders = 10,
        seasons = emptyList(),
        torrentLink = "magnet:?xt=urn:btih:${"a".repeat(40)}",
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

    private fun loaded(name: String, catalogKey: String?) = TitleLoadResult(
        storedTitleId = 42,
        card = TitleCardModel(mediaType = MediaType.MOVIE, title = name),
        episodes = TitleEpisodesModel.EMPTY,
        torrents = emptyList(),
        detailsError = null,
        catalogKey = catalogKey,
        catalog = TitleCatalog(),
        resumeFileIndex = 0,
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
    ): Fixture {
        val updates = MutableSharedFlow<TitleCatalogUpdate>(extraBufferCapacity = 4)
        val activePlayback = MutableStateFlow<PlaybackRequest?>(null)
        val adding = MutableStateFlow<Set<String>>(emptySet())
        val service = mock<TitleScreenScenarioService> {
            on { this.activePlayback } doReturn activePlayback
            on { this.adding } doReturn adding
            on { this.catalogUpdates } doReturn updates
            on { load(any()) } doSuspendableAnswer { invocation -> loadResult(invocation.getArgument(0)) }
            on { search(any()) } doReturn searchOutcome
            on { watch(any(), anyOrNull(), anyOrNull(), any()) } doReturn watchOutcome
            on { reload(any(), any(), anyOrNull(), any()) } doReturn TitleReloadResult(
                TitleEpisodesModel.EMPTY,
                emptyList(),
            )
        }
        return Fixture(service, updates)
    }

    private fun Fixture.holder(): TitleStateHolder =
        TitleStateHolder(screen, CoroutineScope(testUnconfinedDispatcher()))

    private class Fixture(val screen: TitleScreenScenarioService, val updates: MutableSharedFlow<TitleCatalogUpdate>)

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
}
