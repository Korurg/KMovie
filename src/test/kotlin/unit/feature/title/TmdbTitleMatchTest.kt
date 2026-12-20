package com.github.korurg.unit.feature.title

import com.github.korurg.feature.title.domain.chooseTitleMatch
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Auto-linking used to take the first result of a search. That pinned a remake, a
 * different year or a series onto a film permanently; only a confident match is
 * attached now.
 */
class TmdbTitleMatchTest {

    private fun title(id: Long, name: String, year: Int?, type: MediaType = MediaType.MOVIE) = TmdbTitle(
        id = TmdbId(id),
        type = type,
        title = name,
        originalTitle = name,
        releaseYear = year,
        overview = "",
        posterPath = null,
        backdropPath = null,
        voteAverage = 0.0,
        voteCount = 0,
        genreIds = emptyList(),
    )

    @Test
    fun `the exact name and year win over an earlier result`() {
        val results = listOf(
            title(1, "Dune", 1984),
            title(2, "Dune", 2021),
        )

        assertEquals(2L, chooseTitleMatch("Dune", MediaType.MOVIE, 2021, results)?.id?.value)
    }

    @Test
    fun `a different result type is never taken`() {
        val results = listOf(title(1, "Dune", 2021, MediaType.TV))

        assertNull(chooseTitleMatch("Dune", MediaType.MOVIE, 2021, results))
    }

    @Test
    fun `without a year only an unambiguous name matches`() {
        val results = listOf(
            title(1, "Dune", 1984),
            title(2, "Dune", 2021),
        )

        assertNull(chooseTitleMatch("Dune", MediaType.MOVIE, null, results))
    }

    @Test
    fun `a remake is rejected when the year differs`() {
        val results = listOf(
            title(1, "Dune", 1984),
            title(2, "Dune", 2021),
        )

        assertNull(chooseTitleMatch("Dune", MediaType.MOVIE, 1999, results))
    }

    @Test
    fun `a result without a year is not a confident match for a known year`() {
        val results = listOf(title(1, "Dune", null))

        assertNull(chooseTitleMatch("Dune", MediaType.MOVIE, 2021, results))
    }

    @Test
    fun `an empty or wholly different search attaches nothing`() {
        assertNull(chooseTitleMatch("Dune", MediaType.MOVIE, 2021, emptyList()))
        assertNull(chooseTitleMatch("Dune", MediaType.MOVIE, 2021, listOf(title(1, "Arrival", 2016))))
    }
}
