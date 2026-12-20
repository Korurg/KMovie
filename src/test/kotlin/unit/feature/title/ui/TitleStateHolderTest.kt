package com.github.korurg.unit.feature.title.ui

import com.github.korurg.feature.title.TitleScreenService
import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleCatalog
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleLoadResult
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitleRelease
import com.github.korurg.feature.title.domain.TitleReleaseResponse
import com.github.korurg.feature.title.domain.TitleReloadResult
import com.github.korurg.feature.title.domain.TitleSearchOutcome
import com.github.korurg.feature.title.domain.TitleSearchQuery
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.ui.ReleaseFilters
import com.github.korurg.feature.title.ui.TitleStateHolder
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

    private fun holder(fake: FakeTitleScreenService): TitleStateHolder =
        TitleStateHolder(fake, CoroutineScope(testUnconfinedDispatcher()))

    @Test
    fun `reset clears the stored id, the resume file and the notice`() {
        val fake = FakeTitleScreenService()
        fake.loadResult = {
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
                catalog = TitleCatalog(),
                resumeFileIndex = 7,
            )
        }
        fake.searchOutcome = TitleSearchOutcome.Success(
            response = TitleReleaseResponse(items = listOf(release)),
            responseSeason = null,
            evaluations = emptyMap(),
            bestKey = null,
        )
        val state = holder(fake)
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
        val fake = FakeTitleScreenService()
        val state = holder(fake)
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
        val fake = FakeTitleScreenService()
        fake.loadResult = { target ->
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
                    catalog = TitleCatalog(),
                    resumeFileIndex = 3,
                )
            } else {
                TitleLoadResult(
                    storedTitleId = null,
                    card = null,
                    episodes = TitleEpisodesModel.EMPTY,
                    torrents = emptyList(),
                    detailsError = null,
                    catalog = TitleCatalog(),
                    resumeFileIndex = 0,
                )
            }
        }
        fake.searchOutcome = TitleSearchOutcome.Success(
            response = TitleReleaseResponse(items = listOf(release)),
            responseSeason = null,
            evaluations = emptyMap(),
            bestKey = null,
        )
        val state = holder(fake)
        state.onOpen(target("Dune"))
        state.onWatch(release)
        assertEquals(MessageKey.WATCHING, state.state.value.notice)

        state.onOpen(target("Arrival"))

        assertEquals("Arrival", (state.state.value.target as TitleOpenTarget.Release).name)
        assertNull(state.state.value.storedTitleId)
        assertEquals(0, state.state.value.resumeFileIndex)
        assertNull(state.state.value.notice)
    }

    private class FakeTitleScreenService : TitleScreenService {
        var loadResult: (TitleOpenTarget) -> TitleLoadResult = { target ->
            TitleLoadResult(
                storedTitleId = null,
                card = null,
                episodes = TitleEpisodesModel.EMPTY,
                torrents = emptyList(),
                detailsError = null,
                catalog = TitleCatalog(),
                resumeFileIndex = 0,
            )
        }
        var searchOutcome: TitleSearchOutcome = TitleSearchOutcome.Success(
            response = TitleReleaseResponse(),
            responseSeason = null,
            evaluations = emptyMap(),
            bestKey = null,
        )
        var watchOutcome: TitleWatchOutcome = TitleWatchOutcome.Watching

        override suspend fun load(target: TitleOpenTarget): TitleLoadResult = loadResult(target)

        override suspend fun reload(
            titleId: Long,
            catalog: TitleCatalog,
            resumeFile: TitleCardModel.ResumeFile?,
            includeResumeFile: Boolean,
        ): TitleReloadResult = TitleReloadResult(TitleEpisodesModel.EMPTY, emptyList())

        override suspend fun search(query: TitleSearchQuery): TitleSearchOutcome = searchOutcome

        override suspend fun watch(
            releaseKey: String,
            titleId: Long?,
            continued: EpisodeRef?,
            pickAudio: suspend (List<AudioOption>) -> AudioOption?,
        ): TitleWatchOutcome = watchOutcome

        override suspend fun audioOptions(releaseKey: String): List<AudioOption> = emptyList()

        override suspend fun rateAudio(releaseKey: String, option: AudioOption, rating: Int): List<AudioOption> =
            emptyList()

        override suspend fun playEpisode(titleId: Long?, episode: TitleEpisodeRow) = Unit

        override fun playResume(titleId: Long?, resume: TitleCardModel.ResumeFile?, resumeFileIndex: Int) = Unit

        override val activePlayback: StateFlow<PlaybackRequest?> = MutableStateFlow<PlaybackRequest?>(null)

        override val adding: StateFlow<Set<String>> = MutableStateFlow<Set<String>>(emptySet())
    }
}
