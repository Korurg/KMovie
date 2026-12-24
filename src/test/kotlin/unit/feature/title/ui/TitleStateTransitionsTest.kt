package com.github.korurg.unit.feature.title.ui

import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.ui.TitleUiState
import com.github.korurg.feature.title.ui.withEpisodes
import com.github.korurg.shared.episode.EpisodeRef
import kotlin.test.Test
import kotlin.test.assertEquals

/** Automatic season selection when episodes or the card reload. */
class TitleStateTransitionsTest {

    private val upNext = TitleEpisodeRow(
        ref = EpisodeRef(season = 1, episode = 1),
        name = null,
        airDate = null,
        runtimeMinutes = null,
        stillPath = null,
        filePath = null,
        fileIndex = 0,
        torrentHash = null,
        progress = null,
    )
    private val next = TitleEpisodesModel(
        seasons = emptyList(),
        continueWatching = null,
        upNext = upNext,
    )

    @Test
    fun `a reload keeps the season picked in the episode list`() {
        val current = TitleUiState(season = 5, selectedSeason = 5, seasonListPinned = true)

        val updated = current.withEpisodes(next, card = null)

        assertEquals(5, updated.season)
        assertEquals(5, updated.selectedSeason)
    }

    @Test
    fun `before a manual pick the season follows the next episode`() {
        val updated = TitleUiState().withEpisodes(next, card = null)

        assertEquals(1, updated.season)
        assertEquals(1, updated.selectedSeason)
    }
}
