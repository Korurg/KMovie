package com.github.korurg.integration.database

import com.github.korurg.database.TasteRepository
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Write side of the taste survey: show cards, toggles, ratings and rollbacks. */
class TasteRepositoryWriteTest : EpisodeDatabaseFixture() {

    private val repository = TasteRepository(sql)

    private fun newTitle(name: String): Long = titles.saveReleaseTitle(MediaType.MOVIE, name, 2020).id

    private fun preference(propertyId: Long) = repository.preferences().first { it.propertyId == propertyId }

    @Test
    fun `toggling statements updates score and answers count without double counting`() {
        val review = repository.startReview(
            titleId = newTitle("Toggle"),
            statementIds = listOf(101L, 102L, 201L, 301L, 401L),
            shownAt = 100,
            expiresAt = 200,
        )

        val firstOn = repository.toggleStatement(review.id, 101L, Language.RU, now = 150)
        assertTrue(firstOn.selected)
        assertEquals(101L, firstOn.statementId)
        assertEquals(2, firstOn.delta)
        assertEquals(2, preference(1).score)
        assertEquals(1, preference(1).answersCount)

        repository.toggleStatement(review.id, 102L, Language.RU, now = 160)
        assertEquals(3, preference(1).score)
        assertEquals(2, preference(1).answersCount)

        val firstOff = repository.toggleStatement(review.id, 101L, Language.RU, now = 170)
        assertEquals(false, firstOff.selected)
        assertEquals(1, preference(1).score)
        assertEquals(1, preference(1).answersCount)

        repository.toggleStatement(review.id, 102L, Language.RU, now = 180)
        assertEquals(0, preference(1).score)
        assertEquals(0, preference(1).answersCount)

        val again = repository.toggleStatement(review.id, 102L, Language.RU, now = 190)
        assertTrue(again.selected)
        assertEquals(1, preference(1).score)
        assertEquals(1, preference(1).answersCount)
    }

    @Test
    fun `reshow keeps statements and first rating only extends the window`() {
        val titleId = newTitle("Reshow")
        val review = repository.startReview(
            titleId = titleId,
            statementIds = listOf(101L, 201L, 301L, 401L, 1801L),
            shownAt = 1_000,
            expiresAt = 2_000,
        )
        assertEquals(titleId, review.titleId)
        assertNull(review.rating)
        assertNull(review.ratedAt)
        assertEquals(1_000, review.createdAt)
        assertEquals(review, repository.reviewByTitle(titleId))
        val offered = repository.reviewStatements(review.id, Language.RU)
        assertEquals(listOf(1, 2, 3, 4, 5), offered.map { it.slot })
        assertTrue(offered.none { it.selected })

        repository.toggleStatement(review.id, 101L, Language.RU, now = 1_500)
        val reshow = repository.reshowReview(review.id, shownAt = 3_000, expiresAt = 4_000)
        assertEquals(3_000, reshow.shownAt)
        assertEquals(4_000, reshow.expiresAt)
        assertEquals(3_000, reshow.updatedAt)
        assertEquals(1_000, reshow.createdAt)
        assertNull(reshow.rating)
        assertEquals(
            listOf(true, false, false, false, false),
            repository.reviewStatements(review.id, Language.RU).map { it.selected },
        )
        assertEquals(2, preference(1).score)
        assertEquals(1, preference(1).answersCount)

        val rated = repository.saveRating(review.id, 7, now = 3_500, firstRatingExpiresAt = 5_000)
        assertEquals(7, rated.rating)
        assertEquals(3_500, rated.ratedAt)
        assertEquals(5_000, rated.expiresAt)
        assertEquals(3_500, rated.updatedAt)
        assertEquals(2, preference(1).score)
        assertEquals(1, preference(1).answersCount)

        val rerated = repository.saveRating(review.id, 9, now = 4_500, firstRatingExpiresAt = 9_000)
        assertEquals(9, rerated.rating)
        assertEquals(3_500, rerated.ratedAt)
        assertEquals(5_000, rerated.expiresAt)
        assertEquals(4_500, rerated.updatedAt)
        assertEquals(2, preference(1).score)
        assertEquals(1, preference(1).answersCount)
    }

    @Test
    fun `start review rolls back when an offered statement is invalid`() {
        val titleId = newTitle("Rollback")

        assertFailsWith<Exception> {
            repository.startReview(titleId, listOf(101L, 999_999L), shownAt = 100, expiresAt = 200)
        }

        assertNull(repository.reviewByTitle(titleId))
    }
}
