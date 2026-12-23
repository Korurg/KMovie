package com.github.korurg.integration.database

import com.github.korurg.database.TasteRepository
import com.github.korurg.database.domain.application.TitleSaveRequest
import com.github.korurg.database.domain.application.TitleTranslation
import com.github.korurg.database.domain.tmdb.TmdbTitleSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslation
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Read side of the taste survey against the real SQLite schema and seed. */
class TasteRepositoryReadTest : EpisodeDatabaseFixture() {

    private val repository = TasteRepository(sql)

    private fun tmdbTitle(
        mediaType: MediaType,
        tmdbId: Long,
        titleRu: String,
        titleEn: String,
        genreIds: List<Int>,
    ): Long {
        val posterPath = "/poster.jpg"
        tmdbTitles.saveTitle(
            TmdbTitleSaveRequest(
                mediaType = mediaType,
                tmdbId = tmdbId,
                translation = TmdbTitleTranslation(Language.RU, titleRu),
                genreIds = genreIds,
                posterPath = posterPath,
            ),
            now = 1,
        )
        tmdbTitles.saveTitle(
            TmdbTitleSaveRequest(
                mediaType = mediaType,
                tmdbId = tmdbId,
                translation = TmdbTitleTranslation(Language.EN, titleEn),
            ),
            now = 2,
        )
        return titles.saveTitle(
            TitleSaveRequest(
                mediaType = mediaType,
                tmdbId = tmdbId,
                translation = TitleTranslation(Language.RU, titleRu, null, null),
                posterPath = posterPath,
                backdropPath = null,
                releaseYear = 2020,
                voteAverage = null,
            ),
        ).id
    }

    @Test
    fun `current review and its statements follow the window and language`() {
        val title = titles.saveReleaseTitle(MediaType.MOVIE, "Current", 2020)
        execute(
            "INSERT INTO taste_review (id, title_id, rating, rated_at, shown_at, expires_at, created_at, updated_at) " +
                "VALUES (100, ${title.id}, NULL, NULL, 100, 200, 100, 100)",
        )
        execute(
            "INSERT INTO taste_review_statement (review_id, slot, statement_id, selected) " +
                "VALUES (100, 1, 101, 1), (100, 2, 1801, 0)",
        )

        val active = assertNotNull(repository.currentReview(150))
        assertEquals(title.id, active.titleId)
        assertEquals(200, active.expiresAt)
        assertNull(repository.currentReview(200))

        val statements = repository.reviewStatements(100, Language.RU)
        assertEquals(listOf(1, 2), statements.map { it.slot })
        assertEquals(listOf(true, false), statements.map { it.selected })
        assertEquals("Хорошо, что в фильме много экшена", statements.first().text)
    }

    @Test
    fun `candidates keep watched or dropped unrated titles with local names and genres`() {
        val movie = tmdbTitle(MediaType.MOVIE, 693134, "Дюна", "Dune", listOf(28, 878))
        val series = tmdbTitle(MediaType.TV, 1399, "Игра престолов", "Game of Thrones", listOf(18, 10759))
        val fallback = titles.saveReleaseTitle(MediaType.MOVIE, "Release Fallback", 2024).id
        val watching = titles.saveReleaseTitle(MediaType.MOVIE, "Watching", 2024).id
        val rated = titles.saveReleaseTitle(MediaType.MOVIE, "Rated", 2024).id
        val unratedReviewed = titles.saveReleaseTitle(MediaType.TV, "Unrated Reviewed", 2024).id
        statuses.setStatus(movie, TitleStatus.WATCHED, now = 1)
        statuses.setStatus(series, TitleStatus.DROPPED, now = 1)
        statuses.setStatus(fallback, TitleStatus.WATCHED, now = 1)
        statuses.setStatus(watching, TitleStatus.WATCHING, now = 1)
        statuses.setStatus(rated, TitleStatus.WATCHED, now = 1)
        statuses.setStatus(unratedReviewed, TitleStatus.WATCHED, now = 1)
        execute(
            "INSERT INTO taste_review (title_id, rating, shown_at, expires_at, created_at, updated_at) " +
                "VALUES ($rated, 8, 1, 2, 1, 1), ($unratedReviewed, NULL, 1, 2, 1, 1)",
        )

        val candidates = repository.candidates(Language.RU).associateBy { it.titleId }

        assertEquals(setOf(movie, series, fallback, unratedReviewed), candidates.keys)
        val movieRecord = candidates.getValue(movie)
        assertEquals("Дюна", movieRecord.name)
        assertEquals("/poster.jpg", movieRecord.posterPath)
        assertEquals(MediaType.MOVIE, movieRecord.mediaType)
        assertEquals(setOf(28, 878), movieRecord.genres)
        val seriesRecord = candidates.getValue(series)
        assertEquals("Игра престолов", seriesRecord.name)
        assertEquals(MediaType.TV, seriesRecord.mediaType)
        assertEquals(setOf(18, 10759), seriesRecord.genres)
        val fallbackRecord = candidates.getValue(fallback)
        assertEquals("Release Fallback", fallbackRecord.name)
        assertTrue(fallbackRecord.genres.isEmpty())

        val english = repository.candidates(Language.EN).associateBy { it.titleId }
        assertEquals("Dune", english.getValue(movie).name)
        assertEquals("Game of Thrones", english.getValue(series).name)
    }

    @Test
    fun `statements and preferences are read with localized text and values`() {
        val statements = repository.statements(Language.RU)
        assertEquals(160, statements.size)
        val action = statements.first { it.statementId == 101L }
        assertEquals(1, action.propertyId)
        assertEquals(2, action.delta)
        assertEquals("Хорошо, что в фильме много экшена", action.text)
        assertEquals(mapOf(MediaType.MOVIE to setOf(28), MediaType.TV to setOf(10759)), action.genres)
        val pacing = statements.first { it.statementId == 1801L }
        assertTrue(pacing.genres.isEmpty())

        execute("UPDATE taste_preference SET score = 3, answers_count = 2, updated_at = 555 WHERE property_id = 1")
        val actionPreference = repository.preferences().first { it.propertyId == 1L }
        assertEquals(3, actionPreference.score)
        assertEquals(2, actionPreference.answersCount)
    }
}
