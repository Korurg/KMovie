package com.github.korurg.unit.feature.search.mapper

import com.github.korurg.feature.library.domain.LibraryFailure
import com.github.korurg.feature.library.domain.WatchOutcome
import com.github.korurg.feature.search.domain.SearchWatchFailure
import com.github.korurg.feature.search.domain.SearchWatchOutcome
import com.github.korurg.feature.search.mapper.toSearchWatchOutcome
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchWatchMapperTest {

    @Test
    fun `watching maps to watching`() {
        assertEquals(SearchWatchOutcome.Watching, WatchOutcome.Watching.toSearchWatchOutcome())
    }

    @Test
    fun `every library failure keeps its reason on the search screen`() {
        val expected = mapOf(
            LibraryFailure.NO_LINK to SearchWatchFailure.NO_LINK,
            LibraryFailure.IN_PROGRESS to SearchWatchFailure.IN_PROGRESS,
            LibraryFailure.SERVER_UNAVAILABLE to SearchWatchFailure.SERVER_UNAVAILABLE,
            LibraryFailure.REQUEST_REJECTED to SearchWatchFailure.REQUEST_REJECTED,
            LibraryFailure.UNEXPECTED to SearchWatchFailure.UNEXPECTED,
            LibraryFailure.NO_VIDEO to SearchWatchFailure.NO_VIDEO,
            LibraryFailure.EPISODE_NOT_FOUND to SearchWatchFailure.EPISODE_NOT_FOUND,
        )

        expected.forEach { (libraryFailure, searchFailure) ->
            assertEquals(
                SearchWatchOutcome.Failed(searchFailure),
                WatchOutcome.Failed(libraryFailure).toSearchWatchOutcome(),
            )
        }
    }
}
