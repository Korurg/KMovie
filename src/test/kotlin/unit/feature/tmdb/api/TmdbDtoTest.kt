package com.github.korurg.unit.feature.tmdb.api

import com.github.korurg.feature.tmdb.api.response.PagedResponse
import com.github.korurg.feature.tmdb.api.response.RawConfiguration
import com.github.korurg.feature.tmdb.api.response.RawEpisode
import com.github.korurg.feature.tmdb.api.response.RawError
import com.github.korurg.feature.tmdb.api.response.RawGenreList
import com.github.korurg.feature.tmdb.api.response.RawSeasonDetails
import com.github.korurg.feature.tmdb.api.response.RawTitle
import com.github.korurg.feature.tmdb.api.response.RawTitleDetails
import com.github.korurg.shared.serialization.AppJson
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
    private val json = AppJson.network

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
    fun `configuration reads the image base urls and sizes`() {
        val wire = """
            {
              "images": {
                "base_url": "http://image.tmdb.org/t/p/",
                "secure_base_url": "https://image.tmdb.org/t/p/",
                "poster_sizes": ["w92", "w342", "original"],
                "backdrop_sizes": ["w780", "original"]
              },
              "change_keys": ["adult", "images"]
            }
        """.trimIndent()

        val configuration = json.decodeFromString(RawConfiguration.serializer(), wire)

        assertEquals("http://image.tmdb.org/t/p/", configuration.images.baseUrl)
        assertEquals("https://image.tmdb.org/t/p/", configuration.images.secureBaseUrl)
        assertEquals(listOf("w92", "w342", "original"), configuration.images.posterSizes)
        assertEquals(listOf("w780", "original"), configuration.images.backdropSizes)
        assertEquals(listOf("adult", "images"), configuration.changeKeys)
    }

    @Test
    fun `a genre list reads its entries`() {
        val wire = """
            {"genres":[{"id":28,"name":"Action"},{"id":878,"name":"Science Fiction"}]}
        """.trimIndent()

        val genres = json.decodeFromString(RawGenreList.serializer(), wire)

        assertEquals(2, genres.genres.size)
        assertEquals(28, genres.genres[0].id)
        assertEquals("Action", genres.genres[0].name)
        assertEquals("Science Fiction", genres.genres[1].name)
    }

    @Test
    fun `a paged response reads the total fields and results`() {
        val wire = """
            {
              "page": 2,
              "results": [
                {"id": 438631, "title": "Dune", "release_date": "2021-09-15"}
              ],
              "total_pages": 5,
              "total_results": 100
            }
        """.trimIndent()

        val paged = json.decodeFromString(PagedResponse.serializer(RawTitle.serializer()), wire)

        assertEquals(2, paged.page)
        assertEquals(5, paged.totalPages)
        assertEquals(100, paged.totalResults)
        assertEquals("Dune", paged.results.single().title)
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
              "production_companies": [
                {"id": 923, "name": "Legendary Pictures", "logo_path": "/logo.png", "origin_country": "US"}
              ],
              "spoken_languages": [{"iso_639_1": "en", "name": "English"}],
              "credits": {
                "cast": [{"id": 1190668, "name": "Timothée Chalamet", "character": "Paul", "profile_path": null}],
                "crew": [{"id": 137427, "name": "Denis Villeneuve", "job": "Director", "department": "Directing"}]
              },
              "external_ids": {"imdb_id": "tt1160419", "tvdb_id": 12345},
              "seasons": [
                {"id": 1, "season_number": 1, "episode_count": 10, "name": "Season 1",
                 "air_date": "2020-01-01", "poster_path": "/season.jpg", "overview": ""}
              ]
            }
        """.trimIndent()

        val details = json.decodeFromString(RawTitleDetails.serializer(), wire)

        assertEquals("Dune", details.displayTitle)
        assertEquals(155, details.minutes)
        assertEquals(3, details.numberOfSeasons)
        assertEquals(30, details.numberOfEpisodes)
        assertEquals("Science Fiction", details.genres.single().name)
        assertEquals("United States of America", details.productionCountries.single().name)
        assertEquals("Legendary Pictures", details.productionCompanies.single().name)
        assertEquals("/logo.png", details.productionCompanies.single().logoPath)
        assertEquals("English", details.spokenLanguages.single().name)
        assertEquals("en", details.spokenLanguages.single().iso)
        assertEquals("Timothée Chalamet", details.credits?.cast?.single()?.name)
        assertEquals("Director", details.credits?.crew?.single()?.job)
        assertEquals("tt1160419", details.externalIds?.imdbId)
        assertEquals(12345L, details.externalIds?.tvdbId)
        assertEquals("/season.jpg", details.seasons.single().posterPath)
        assertEquals(10, details.seasons.single().episodeCount)
    }

    @Test
    fun `tv details read air dates and episode run time`() {
        val wire = """
            {
              "id": 1399,
              "name": "Game of Thrones",
              "original_name": "Game of Thrones",
              "first_air_date": "2010-04-17",
              "last_air_date": "2019-05-19",
              "episode_run_time": [55],
              "original_language": "en",
              "vote_average": 8.4,
              "vote_count": 22000,
              "status": "Ended",
              "tagline": "Winter is coming",
              "homepage": "https://www.hbo.com/game-of-thrones",
              "overview": "Seven noble families fight for control.",
              "budget": 100000000,
              "revenue": 200000000
            }
        """.trimIndent()

        val details = json.decodeFromString(RawTitleDetails.serializer(), wire)

        assertEquals("Game of Thrones", details.displayTitle)
        assertEquals("Game of Thrones", details.originalDisplayTitle)
        assertEquals("2010-04-17", details.releaseDay)
        assertEquals("2019-05-19", details.lastAirDate)
        assertEquals(55, details.minutes)
        assertEquals("en", details.originalLanguage)
        assertEquals(8.4, details.voteAverage)
        assertEquals(22000, details.voteCount)
        assertEquals("Ended", details.status)
        assertEquals("Winter is coming", details.tagline)
        assertEquals("https://www.hbo.com/game-of-thrones", details.homepage)
        assertEquals(100000000L, details.budget)
        assertEquals(200000000L, details.revenue)
    }

    @Test
    fun `a season response reads its episodes`() {
        val wire = """
            {
              "id": 3624,
              "name": "Season 1",
              "overview": "First season",
              "season_number": 1,
              "air_date": "2020-01-01",
              "episodes": [
                {
                  "id": 12345,
                  "name": "Pilot",
                  "overview": "The first episode",
                  "episode_number": 1,
                  "season_number": 1,
                  "air_date": "2020-01-02",
                  "runtime": 58,
                  "still_path": "/still.jpg"
                }
              ]
            }
        """.trimIndent()

        val season: RawSeasonDetails = json.decodeFromString(RawSeasonDetails.serializer(), wire)
        val episode: RawEpisode = season.episodes.single()

        assertEquals(3624L, season.id)
        assertEquals("Season 1", season.name)
        assertEquals("First season", season.overview)
        assertEquals(1, season.seasonNumber)
        assertEquals("2020-01-01", season.airDate)
        assertEquals(12345L, episode.id)
        assertEquals("Pilot", episode.name)
        assertEquals("The first episode", episode.overview)
        assertEquals(1, episode.episodeNumber)
        assertEquals(1, episode.seasonNumber)
        assertEquals("2020-01-02", episode.airDate)
        assertEquals(58, episode.runtime)
        assertEquals("/still.jpg", episode.stillPath)
    }

    @Test
    fun `an error response reads the status fields`() {
        val wire = """
            {
              "success": false,
              "status_code": 7,
              "status_message": "Invalid API key: You must be granted a valid key."
            }
        """.trimIndent()

        val error = json.decodeFromString(RawError.serializer(), wire)

        assertEquals(false, error.success)
        assertEquals(7, error.statusCode)
        assertEquals("Invalid API key: You must be granted a valid key.", error.statusMessage)
    }
}
