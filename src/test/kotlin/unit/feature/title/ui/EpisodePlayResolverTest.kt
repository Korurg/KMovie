package com.github.korurg.unit.feature.title.ui

import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleReleaseResponse
import com.github.korurg.feature.title.domain.TitleSeasonRow
import com.github.korurg.feature.title.ui.EpisodePlayAction
import com.github.korurg.feature.title.ui.EpisodePlayBlock
import com.github.korurg.feature.title.ui.TitleDetailsModel
import com.github.korurg.feature.title.ui.TitleUiState
import com.github.korurg.feature.title.ui.episodePlayAction
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.video.VideoQuality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What each episode row offers to play: its file, a suitable release, or a reason. */
class EpisodePlayResolverTest {

    private fun release(title: String, seasons: List<Int> = listOf(1)) = SearchResult(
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

    private fun row(season: Int = 1, episode: Int? = 1, filePath: String? = null) = TitleEpisodeRow(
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

    private fun state(
        items: List<SearchResult> = emptyList(),
        season: Int? = 1,
        searched: Boolean = true,
        loading: Boolean = false,
        error: MessageKey? = null,
    ) = TitleUiState(
        response = TitleReleaseResponse(items = items),
        season = season,
        searched = searched,
        releasesLoading = loading,
        releasesError = error,
    )

    @Test
    fun `a downloaded episode plays its own file even when a release exists`() {
        val state = state(items = listOf(release("Show S01E01")))

        assertEquals(
            EpisodePlayAction.File,
            state.episodePlayAction(row(filePath = "Show/S01E01.mkv")),
        )
    }

    @Test
    fun `an episode without a file offers the matching release`() {
        val matching = release("Show S01E02")
        val state = state(items = listOf(release("Show S01E01"), matching))

        assertEquals(
            EpisodePlayAction.Release(matching),
            state.episodePlayAction(row(episode = 2)),
        )
    }

    @Test
    fun `the best release of the episode follows the best key`() {
        val first = release("Show S01E01 A")
        val second = release("Show S01E01 B")
        val state = state(items = listOf(first, second)).copy(bestKey = second.key)

        assertEquals(
            EpisodePlayAction.Release(second),
            state.episodePlayAction(row(episode = 1)),
        )
    }

    @Test
    fun `releases are still loading even when an old matching release is present`() {
        val state = state(items = listOf(release("Show S01E01")), loading = true)

        assertEquals(
            EpisodePlayAction.Unavailable(EpisodePlayBlock.LOADING),
            state.episodePlayAction(row(episode = 1)),
        )
    }

    @Test
    fun `a card that has not searched yet is loading`() {
        val state = state(searched = false)

        assertEquals(
            EpisodePlayAction.Unavailable(EpisodePlayBlock.LOADING),
            state.episodePlayAction(row(episode = 1)),
        )
    }

    @Test
    fun `a release search error blocks the row without a file`() {
        val state = state(items = listOf(release("Show S01E01")), error = MessageKey.SEARCH_FAILED)

        assertEquals(
            EpisodePlayAction.Unavailable(EpisodePlayBlock.SEARCH_FAILED),
            state.episodePlayAction(row(episode = 1)),
        )
    }

    @Test
    fun `a season filter for another season blocks the row`() {
        val state = state(items = listOf(release("Show S02E01", seasons = listOf(2))), season = 1)

        assertEquals(
            EpisodePlayAction.Unavailable(EpisodePlayBlock.SEASON_FILTERED),
            state.episodePlayAction(row(season = 2, episode = 1)),
        )
    }

    @Test
    fun `no suitable release blocks the row`() {
        val state = state(items = listOf(release("Show S01E05")))

        assertEquals(
            EpisodePlayAction.Unavailable(EpisodePlayBlock.NO_RELEASE),
            state.episodePlayAction(row(episode = 1)),
        )
    }

    @Test
    fun `a row without an episode number cannot start a release`() {
        val state = state(items = listOf(release("Show S01E01")))

        assertEquals(
            EpisodePlayAction.Unavailable(EpisodePlayBlock.NO_EPISODE),
            state.episodePlayAction(row(episode = null)),
        )
    }

    @Test
    fun `an unfiltered response offers a release of another season`() {
        val matching = release("Show S02 COMPLETE", seasons = listOf(2))
        val state = state(items = listOf(matching), season = null)

        assertEquals(
            EpisodePlayAction.Release(matching),
            state.episodePlayAction(row(season = 2, episode = 4)),
        )
    }

    @Test
    fun `the details model maps a play action for every episode row`() {
        val fileRow = row(episode = 1, filePath = "Show/S01E01.mkv")
        val releaseRow = row(episode = 2)
        val matching = release("Show S01E02")
        val episodes = TitleEpisodesModel(
            seasons = listOf(
                TitleSeasonRow(
                    season = 1,
                    name = null,
                    airYear = null,
                    episodes = listOf(fileRow, releaseRow),
                    knownEpisodes = 2,
                    availableEpisodes = 1,
                ),
            ),
            continueWatching = null,
        )
        val state = state(items = listOf(matching)).copy(
            card = TitleCardModel(mediaType = MediaType.TV, title = "Show"),
            episodes = episodes,
        )

        val model = assertNotNull(TitleDetailsModel.from(state))

        assertEquals(EpisodePlayAction.File, model.playActions[fileRow.ref])
        assertEquals(EpisodePlayAction.Release(matching), model.playActions[releaseRow.ref])
    }
}
