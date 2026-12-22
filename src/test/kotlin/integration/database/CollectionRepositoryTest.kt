package com.github.korurg.integration.database

import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.application.TitleSaveRequest
import com.github.korurg.database.domain.application.TitleTranslation
import com.github.korurg.database.domain.tmdb.TmdbTitleSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslation
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Batch reads of titles, episodes and TMDB facts used by the collection screen. */
class CollectionRepositoryTest : EpisodeDatabaseFixture() {

    private fun createSeriesTitle(tmdbId: Long, title: String): Long = titles.saveTitle(
        TitleSaveRequest(
            mediaType = MediaType.TV,
            tmdbId = tmdbId,
            translation = TitleTranslation(Language.RU, title, null, null),
            posterPath = null,
            backdropPath = null,
            releaseYear = 2022,
            voteAverage = null,
        ),
    ).id

    @Test
    fun `episode batch groups rows by title in season and number order`() {
        val first = createSeriesTitle(701, "First")
        val second = createSeriesTitle(702, "Second")
        val firstEpisode = episodes.saveEpisodes(first, listOf(EpisodeKey(1, 2)))
        val secondEpisode = episodes.saveEpisodes(first, listOf(EpisodeKey(1, 1)))
        val otherEpisode = episodes.saveEpisodes(second, listOf(EpisodeKey(1, 1)))

        val grouped = collection.episodesByTitleIds(listOf(first, second, 999_999L))

        assertEquals(setOf(first, second), grouped.keys)
        assertEquals(
            listOf(secondEpisode.single().id, firstEpisode.single().id),
            grouped.getValue(first).map { it.id },
        )
        assertEquals(listOf(otherEpisode.single().id), grouped.getValue(second).map { it.id })
        assertTrue(grouped.getValue(first).all { it.titleId == first })
        assertTrue(collection.episodesByTitleIds(emptyList()).isEmpty())
    }

    @Test
    fun `tmdb info batch returns linked titles and skips unlinked and missing`() {
        val linked = createSeriesTitle(703, "Linked")
        tmdbTitles.saveTitle(
            TmdbTitleSaveRequest(
                mediaType = MediaType.TV,
                tmdbId = 703,
                translation = TmdbTitleTranslation(Language.RU, "Linked"),
                status = "Ended",
                numberOfEpisodes = 12,
            ),
        )
        val unlinked = titles.saveReleaseTitle(MediaType.TV, "Release", 2020).id

        val info = collection.tmdbInfoByTitleIds(listOf(linked, unlinked, 999_999L))

        assertEquals(setOf(linked), info.keys)
        assertEquals(703L, info.getValue(linked).tmdbId)
        assertEquals("Ended", info.getValue(linked).status)
        assertEquals(12, info.getValue(linked).numberOfEpisodes)
        assertTrue(collection.tmdbInfoByTitleIds(emptyList()).isEmpty())
    }

    @Test
    fun `episode title mapping returns owning titles in batch`() {
        val first = createSeriesTitle(704, "First")
        val second = createSeriesTitle(705, "Second")
        val firstEpisodes = episodes.saveEpisodes(first, listOf(EpisodeKey(1, 1), EpisodeKey(1, 2)))
        val secondEpisode = episodes.saveEpisodes(second, listOf(EpisodeKey(1, 1))).single()

        val mapping = titles.titleIdsOfEpisodes(
            firstEpisodes.map { it.id } + secondEpisode.id + 999_999L,
        )

        val expected = firstEpisodes.associate { it.id to first } + (secondEpisode.id to second)
        assertEquals(expected, mapping)
        assertTrue(titles.titleIdsOfEpisodes(emptyList()).isEmpty())
    }
}
