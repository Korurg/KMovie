package com.github.korurg.feature.tmdb.api

import com.github.korurg.feature.tmdb.api.response.RawTitle
import com.github.korurg.feature.tmdb.api.response.RawTitleDetails
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Pins the TMDB wire names.
 *
 * The mapper reads `media_type`, `poster_path`, `vote_average` and friends; a typo in
 * a `@SerialName` compiles and silently yields the default, so the shapes are checked
 * against a payload that looks like TMDB's own.
 */
class TmdbDtoTest {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun `a search result reads the underscore names`() {
        val wire = """
            {
              "id": 438631,
              "media_type": "movie",
              "title": "Dune",
              "original_title": "Dune",
              "overview": "Paul Atreides",
              "poster_path": "/d5NXSklXo0qyIYkgV94XAgMIckC.jpg",
              "backdrop_path": "/jYEW5xZkZk2WTrdbMGAPFuBqbDc.jpg",
              "release_date": "2021-09-15",
              "vote_average": 7.8,
              "vote_count": 12345,
              "genre_ids": [878, 12]
            }
        """.trimIndent()

        val raw = json.decodeFromString(RawTitle.serializer(), wire)

        assertEquals("movie", raw.mediaType)
        assertEquals("Dune", raw.displayTitle)
        assertEquals("Dune", raw.originalDisplayTitle)
        assertEquals("/d5NXSklXo0qyIYkgV94XAgMIckC.jpg", raw.posterPath)
        assertEquals("2021-09-15", raw.releaseDay)
        assertEquals(7.8, raw.voteAverage)
        assertEquals(12345, raw.voteCount)
        assertEquals(listOf(878, 12), raw.genreIds)
    }

    @Test
    fun `a series result falls back to the name fields`() {
        val wire = """
            {
              "id": 1399,
              "media_type": "tv",
              "name": "Game of Thrones",
              "original_name": "Game of Thrones",
              "first_air_date": "2010-04-17"
            }
        """.trimIndent()

        val raw = json.decodeFromString(RawTitle.serializer(), wire)

        assertEquals("Game of Thrones", raw.displayTitle)
        assertNull(raw.title)
        assertEquals("2010-04-17", raw.releaseDay)
    }

    @Test
    fun `details read the appended credits and external ids`() {
        val wire = """
            {
              "id": 438631,
              "title": "Dune",
              "runtime": 155,
              "number_of_seasons": 3,
              "number_of_episodes": 30,
              "genres": [{"id": 878, "name": "Science Fiction"}],
              "production_countries": [{"iso_3166_1": "US", "name": "United States of America"}],
              "credits": {"cast": [{"name": "Timothée Chalamet", "character": "Paul", "profile_path": null}], "crew": []},
              "external_ids": {"imdb_id": "tt1160419"},
              "seasons": [{"season_number": 1, "episode_count": 10, "name": "Season 1", "air_date": "2020-01-01", "poster_path": null, "overview": ""}]
            }
        """.trimIndent()

        val details = json.decodeFromString(RawTitleDetails.serializer(), wire)

        assertEquals("Dune", details.displayTitle)
        assertEquals(155, details.minutes)
        assertEquals(3, details.numberOfSeasons)
        assertEquals(30, details.numberOfEpisodes)
        assertEquals("Science Fiction", details.genres.single().name)
        assertEquals("United States of America", details.productionCountries.single().name)
        assertEquals("Timothée Chalamet", details.credits?.cast?.single()?.name)
        assertEquals("tt1160419", details.externalIds?.imdbId)
        assertEquals(10, details.seasons.single().episodeCount)
    }
}
