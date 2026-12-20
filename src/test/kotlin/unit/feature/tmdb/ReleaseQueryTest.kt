package com.github.korurg.unit.feature.tmdb

import com.github.korurg.feature.tmdb.domain.ReleaseQuery
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.feature.tmdb.domain.releaseQueryFor
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Jackett query built for a TMDB title.
 *
 * The query uses the localized title, because the UI language decides what the trackers'
 * releases are named after; the year narrows a shared name to the right film.
 */
class ReleaseQueryTest {

    private fun details(
        title: String = "Дюна: Часть вторая",
        originalTitle: String? = "Dune: Part Two",
        year: Int? = 2024,
    ) = TmdbTitleDetails(
        id = TmdbId.of(693134),
        type = MediaType.MOVIE,
        title = title,
        originalTitle = originalTitle,
        overview = "",
        tagline = "",
        posterPath = null,
        backdropPath = null,
        releaseYear = year,
        voteAverage = 0.0,
        voteCount = 0,
        genres = emptyList(),
        countries = emptyList(),
        minutes = null,
        seasons = emptyList(),
        numberOfSeasons = null,
        numberOfEpisodes = null,
        imdbId = null,
        cast = emptyList(),
        directors = emptyList(),
        homepage = null,
    )

    @Test
    fun `the localized title and the year are used`() {
        assertEquals("Дюна: Часть вторая 2024", releaseQueryFor(details()).text)
    }

    @Test
    fun `an English interface searches the English title`() {
        val english = details(title = "Dune: Part Two", originalTitle = "Dune: Part Two")

        assertEquals("Dune: Part Two 2024", releaseQueryFor(english).text)
    }

    @Test
    fun `the title is used even when TMDB also knows the original one`() {
        // The original title is not a fallback for this: the language of the UI wins.
        val details = details(title = "Дюна: Часть вторая", originalTitle = "Dune: Part Two")

        assertEquals("Дюна: Часть вторая 2024", releaseQueryFor(details).text)
    }

    @Test
    fun `year is optional`() {
        val query = releaseQueryFor(details(year = null))
        assertEquals("Дюна: Часть вторая", query.text)
        assertEquals(null, query.year)
    }

    @Test
    fun `parts are kept apart for callers that want them`() {
        assertEquals(ReleaseQuery("Дюна: Часть вторая", 2024), releaseQueryFor(details()))
    }
}
