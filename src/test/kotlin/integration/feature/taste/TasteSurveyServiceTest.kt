package com.github.korurg.integration.feature.taste

import com.github.korurg.database.TasteRepository
import com.github.korurg.feature.taste.TasteSurveyService
import com.github.korurg.feature.taste.domain.TastePreferenceRules
import com.github.korurg.feature.taste.domain.TasteWindow
import com.github.korurg.integration.database.EpisodeDatabaseFixture
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Survey service behavior against the real database and seeded dictionary. */
class TasteSurveyServiceTest : EpisodeDatabaseFixture() {

    private var language = Language.RU
    private var now = 1_000L
    private val repository = TasteRepository(sql)
    private val surveyService = TasteSurveyService(repository, { language }, { now }, Random(7))

    private fun watchedTitle(name: String): Long {
        val id = titles.saveReleaseTitle(MediaType.MOVIE, name, 2020).id
        statuses.setStatus(id, TitleStatus.WATCHED, now = 1)
        return id
    }

    @Test
    fun `first card rotates after the window and hides without candidates`() = runBlocking {
        val alpha = watchedTitle("Alpha")
        val beta = watchedTitle("Beta")

        val first = assertNotNull(surveyService.loadCard())

        assertTrue(first.titleId == alpha || first.titleId == beta)
        assertEquals(5, first.statements.size)
        assertNull(first.rating)
        assertEquals(TasteWindow.expiresAt(now), first.expiresAt)

        now = first.expiresAt
        val second = assertNotNull(surveyService.loadCard())
        assertTrue(second.titleId != first.titleId)

        statuses.setStatus(alpha, TitleStatus.WATCHING, now = 2)
        statuses.setStatus(beta, TitleStatus.WATCHING, now = 2)
        now = second.expiresAt
        assertNull(surveyService.loadCard())
    }

    @Test
    fun `toggle, reshow and rating preserve statements and extend only once`() = runBlocking {
        val titleId = watchedTitle("Only")
        val card = assertNotNull(surveyService.loadCard())
        assertEquals(titleId, card.titleId)
        val chosen = card.statements.first()
        val toggled = assertNotNull(surveyService.toggleStatement(chosen.statementId))

        assertTrue(toggled.statements.first { it.statementId == chosen.statementId }.selected)
        val preference = surveyService.preferences().single { it.answersCount > 0 }
        assertEquals(1, preference.answersCount)
        assertTrue(preference.preference > -1.0 && preference.preference < 1.0)
        assertTrue(preference.preference != 0.0)

        now = card.expiresAt
        val reshow = assertNotNull(surveyService.loadCard())

        assertEquals(titleId, reshow.titleId)
        assertEquals(TasteWindow.expiresAt(now), reshow.expiresAt)
        assertNull(reshow.rating)
        assertTrue(reshow.statements.first { it.statementId == chosen.statementId }.selected)
        val afterReshow = surveyService.preferences().single { it.propertyId == preference.propertyId }
        assertEquals(preference.score, afterReshow.score)
        assertEquals(preference.answersCount, afterReshow.answersCount)

        val ratingAt = now + 1_000
        now = ratingAt
        val active = assertNotNull(surveyService.loadCard())
        val rated = assertNotNull(surveyService.saveRating(8))

        assertEquals(8, rated.rating)
        assertEquals(TasteWindow.expiresAt(ratingAt), rated.expiresAt)
        assertTrue(rated.expiresAt > active.expiresAt)
        val afterRating = surveyService.preferences().single { it.propertyId == preference.propertyId }
        assertEquals(preference.score, afterRating.score)
        assertEquals(preference.answersCount, afterRating.answersCount)

        now = ratingAt + 1_000
        val edited = assertNotNull(surveyService.saveRating(9))
        assertEquals(9, edited.rating)
        assertEquals(TasteWindow.expiresAt(ratingAt), edited.expiresAt)
        val stored = assertNotNull(repository.reviewByTitle(titleId))
        assertEquals(ratingAt, stored.ratedAt)
        assertEquals(TasteWindow.expiresAt(ratingAt), stored.expiresAt)
        now = edited.expiresAt
        assertNull(surveyService.loadCard())
    }

    @Test
    fun `language change rereads statement texts`() = runBlocking {
        watchedTitle("Language")
        val ru = assertNotNull(surveyService.loadCard())
        assertTrue(ru.statements.all { it.text.startsWith("Хорошо") || it.text.startsWith("Жаль") })

        language = Language.EN
        val en = assertNotNull(surveyService.loadCard())

        assertEquals(ru.titleId, en.titleId)
        assertTrue(en.statements.all { it.text.startsWith("It is") })
    }

    @Test
    fun `repository errors return empty results instead of crashing`() = runBlocking {
        execute("DROP TABLE taste_review")
        assertNull(surveyService.loadCard())
        execute("DROP TABLE taste_preference")
        assertTrue(surveyService.preferences().isEmpty())
    }

    @Test
    fun `normalization shrinks one vote and stays within bounds`() {
        assertEquals(0.0, TastePreferenceRules.normalize(0, 0))
        val oneVote = TastePreferenceRules.normalize(-2, 1)
        assertEquals(-1.0 / 6.0, oneVote, 1e-9)
        assertTrue(oneVote > -1.0 && oneVote < 0.0)
        val manyVotes = TastePreferenceRules.normalize(-200, 100)
        assertTrue(manyVotes < -0.9 && manyVotes > -1.0)
        assertEquals(0.0, TastePreferenceRules.normalize(0, 2), 1e-9)
    }
}
