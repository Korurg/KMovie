package com.github.korurg.unit.feature.title.mapper

import com.github.korurg.feature.library.domain.EpisodeFilePlayback
import com.github.korurg.feature.library.domain.LibraryFailure
import com.github.korurg.feature.library.domain.WatchOutcome
import com.github.korurg.feature.title.domain.TitleEpisodePlayback
import com.github.korurg.feature.title.domain.TitleWatchFailure
import com.github.korurg.feature.title.domain.TitleWatchOutcome
import com.github.korurg.feature.title.mapper.toEpisodeFilePlayback
import com.github.korurg.feature.title.mapper.toTitleWatchOutcome
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.video.VideoQuality
import kotlin.test.Test
import kotlin.test.assertEquals

class TitleWatchMapperTest {

    @Test
    fun `watching maps to watching`() {
        assertEquals(TitleWatchOutcome.Watching, WatchOutcome.Watching.toTitleWatchOutcome())
    }

    @Test
    fun `every library failure keeps its reason on the title card`() {
        val expected = mapOf(
            LibraryFailure.NO_LINK to TitleWatchFailure.NO_LINK,
            LibraryFailure.IN_PROGRESS to TitleWatchFailure.IN_PROGRESS,
            LibraryFailure.SERVER_UNAVAILABLE to TitleWatchFailure.SERVER_UNAVAILABLE,
            LibraryFailure.REQUEST_REJECTED to TitleWatchFailure.REQUEST_REJECTED,
            LibraryFailure.UNEXPECTED to TitleWatchFailure.UNEXPECTED,
            LibraryFailure.NO_VIDEO to TitleWatchFailure.NO_VIDEO,
            LibraryFailure.EPISODE_NOT_FOUND to TitleWatchFailure.EPISODE_NOT_FOUND,
        )

        expected.forEach { (libraryFailure, titleFailure) ->
            assertEquals(
                TitleWatchOutcome.Failed(titleFailure),
                WatchOutcome.Failed(libraryFailure).toTitleWatchOutcome(),
            )
        }
    }

    @Test
    fun `episode playback request copies every field to the library request`() {
        val release = SearchResult(
            title = "Show S01E02",
            size = 1_000,
            quality = VideoQuality.P1080,
            categories = emptyList(),
            audio = emptyList(),
            seasons = listOf(1),
            seeders = 10,
            peers = null,
            episodeCount = 1,
            avgEpisodeSeconds = null,
            totalSeconds = null,
            magnetUri = "magnet:show",
        )
        val request = TitleEpisodePlayback(
            torrentHash = "hash",
            filePath = "Show/S01E02.mkv",
            fileId = 7,
            release = release,
            titleId = 42,
            seasonNumber = 1,
            restartFromBeginning = true,
        )

        assertEquals(
            EpisodeFilePlayback(
                torrentHash = "hash",
                filePath = "Show/S01E02.mkv",
                fileId = 7,
                result = release,
                titleId = 42,
                seasonNumber = 1,
                restartFromBeginning = true,
            ),
            request.toEpisodeFilePlayback(),
        )
    }
}
