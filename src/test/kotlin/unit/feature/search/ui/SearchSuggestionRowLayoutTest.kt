package com.github.korurg.unit.feature.search.ui

import com.github.korurg.feature.search.domain.SearchSuggestion
import com.github.korurg.feature.search.ui.searchSuggestionRowLayout
import com.github.korurg.shared.media.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchSuggestionRowLayoutTest {

    private fun suggestion(id: Int) = SearchSuggestion(
        id = id,
        type = MediaType.MOVIE,
        title = "Title $id",
        originalTitle = null,
        overview = "",
        posterPath = null,
        backdropPath = null,
        releaseYear = 2024,
        voteAverage = 7.0,
        voteCount = 1,
        genreIds = emptyList(),
    )

    @Test
    fun `all suggestions stay visible when they fit the row`() {
        val layout = searchSuggestionRowLayout(listOf(suggestion(1), suggestion(2)), slots = 3)

        assertEquals(listOf(1, 2), layout.visible.map { it.id })
        assertFalse(layout.showAll)
    }

    @Test
    fun `the last slot becomes show all when suggestions overflow`() {
        val layout = searchSuggestionRowLayout(List(5) { suggestion(it) }, slots = 3)

        assertEquals(listOf(0, 1), layout.visible.map { it.id })
        assertTrue(layout.showAll)
    }

    @Test
    fun `a single slot shows the first suggestion instead of hiding every result`() {
        val layout = searchSuggestionRowLayout(List(5) { suggestion(it) }, slots = 1)

        assertEquals(listOf(0), layout.visible.map { it.id })
        assertFalse(layout.showAll)
    }
}
