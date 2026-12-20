package com.github.korurg.unit.feature.episodes

import com.github.korurg.feature.episodes.domain.TitleCardBuilder
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.tmdb.domain.TmdbCastMember
import com.github.korurg.feature.tmdb.domain.TmdbGenre
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The card must open for a Jackett result with no TMDB at all, which is the whole
 * point of making the title abstract. These tests pin that: no catalog means fewer
 * filled fields and nothing else.
 */
class TitleCardBuilderTest {

    private val release = TitleTarget.Release(
        name = "Разделение",
        originalName = "Severance",
        year = 2022,
        type = MediaType.TV,
    )

    private val tmdbTarget = TitleTarget.Tmdb(
        id = TmdbId(95396),
        type = MediaType.TV,
        title = "Разделение",
        originalTitle = "Severance",
        releaseYear = 2022,
    )

    private val details = TmdbTitleDetails(
        id = TmdbId(95396),
        type = MediaType.TV,
        title = "Разделение",
        originalTitle = "Severance",
        overview = "Марк работает в корпорации…",
        tagline = "Кто ты на работе?",
        posterPath = "/poster.jpg",
        backdropPath = "/backdrop.jpg",
        releaseYear = 2022,
        voteAverage = 8.7,
        voteCount = 2341,
        genres = listOf(TmdbGenre(18, "Драма")),
        countries = listOf("США"),
        minutes = null,
        seasons = listOf(TmdbSeason(1, "Сезон 1", 9, 2022, null)),
        numberOfSeasons = 2,
        numberOfEpisodes = 19,
        imdbId = "tt11280740",
        cast = listOf(TmdbCastMember("Адам Скотт", "Марк")),
        directors = listOf("Бен Стиллер"),
        homepage = null,
    )

    @Test
    fun `a release alone gives a usable card`() {
        val card = TitleCardBuilder.build(release, details = null)

        assertEquals("Разделение", card.title)
        assertEquals("Severance", card.originalTitle)
        assertEquals(2022, card.releaseYear)
        assertEquals(MediaType.TV, card.mediaType)
        assertTrue(card.isSeries)
        assertFalse(card.hasMetadata)
        // Nothing is invented: the blocks that need a catalog stay empty.
        assertNull(card.overview)
        assertNull(card.posterPath)
        assertNull(card.voteAverage)
        assertTrue(card.genres.isEmpty())
        assertTrue(card.cast.isEmpty())
    }

    @Test
    fun `tmdb details fill the blocks and override the floor`() {
        val card = TitleCardBuilder.build(release, details)

        assertTrue(card.hasMetadata)
        assertEquals("/poster.jpg", card.posterPath)
        assertEquals(8.7, card.voteAverage)
        assertEquals(listOf("Драма"), card.genres)
        assertEquals(listOf("США"), card.countries)
        assertEquals(2, card.numberOfSeasons)
        assertEquals(19, card.numberOfEpisodes)
        assertEquals("tt11280740", card.imdbId)
        assertEquals("Адам Скотт", card.cast.single().name)
    }

    @Test
    fun `a bare tmdb target still has a name`() {
        val card = TitleCardBuilder.build(tmdbTarget, details = null)

        assertEquals("Разделение", card.title)
        assertEquals(2022, card.releaseYear)
        assertFalse(card.hasMetadata)
    }

    @Test
    fun `an empty rating and blank text are not shown`() {
        val empty = details.copy(voteAverage = 0.0, overview = "  ", tagline = "")
        val card = TitleCardBuilder.build(tmdbTarget, empty)

        assertNull(card.voteAverage)
        assertNull(card.overview)
        assertNull(card.tagline)
        assertTrue(card.hasMetadata)
    }

    @Test
    fun `a resume note keeps the season and episode it stopped at`() {
        val resume = TitleTarget.Resume(
            torrentHash = "abc",
            filePath = "Show/S02E05.mkv",
            fileName = "Show/S02E05.mkv",
            name = "Разделение",
            year = 2022,
            type = MediaType.TV,
            season = 2,
            episode = 5,
        )

        val card = TitleCardBuilder.build(resume, details = null)

        assertEquals(2, card.resumeFile?.season)
        assertEquals(5, card.resumeFile?.episode)
    }
}
