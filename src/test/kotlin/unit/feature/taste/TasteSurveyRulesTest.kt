package com.github.korurg.unit.feature.taste

import com.github.korurg.feature.taste.domain.TasteCandidate
import com.github.korurg.feature.taste.domain.TasteGenreKey
import com.github.korurg.feature.taste.domain.TasteRotationRules
import com.github.korurg.feature.taste.domain.TasteStatementOption
import com.github.korurg.feature.taste.domain.TasteStatementPicker
import com.github.korurg.feature.taste.domain.TasteWindow
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Pure rotation, window and statement-picking rules of the taste survey. */
class TasteSurveyRulesTest {

    private fun candidate(
        id: Long = 1,
        status: TitleStatus? = TitleStatus.WATCHED,
        rating: Int? = null,
        mediaType: MediaType = MediaType.MOVIE,
        genres: Set<Int> = emptySet(),
    ) = TasteCandidate(
        titleId = id,
        name = "Title $id",
        posterPath = null,
        mediaType = mediaType,
        status = status,
        rating = rating,
        genres = genres,
    )

    private fun statement(id: Long, propertyId: Long = id, genreKeys: Set<TasteGenreKey> = emptySet()) =
        TasteStatementOption(statementId = id, propertyId = propertyId, genreKeys = genreKeys)

    @Test
    fun `a card lives 24 hours from its first show`() {
        val shownAt = 1_000L
        val expiresAt = TasteWindow.expiresAt(shownAt)

        assertEquals(86_400_000L, TasteWindow.DURATION_MILLIS)
        assertEquals(shownAt + TasteWindow.DURATION_MILLIS, expiresAt)
        assertTrue(TasteWindow.isActive(expiresAt, expiresAt - 1))
        assertFalse(TasteWindow.isActive(expiresAt, expiresAt))
    }

    @Test
    fun `the first rating extends the window and later edits keep it`() {
        val initial = TasteWindow.expiresAt(1_000L)
        val firstRatedAt = 5_000L
        val extended = TasteWindow.expiresAfterRating(initial, previousRatedAt = null, ratedAt = firstRatedAt)

        assertEquals(TasteWindow.expiresAt(firstRatedAt), extended)
        assertTrue(extended > initial)
        assertEquals(
            extended,
            TasteWindow.expiresAfterRating(extended, previousRatedAt = firstRatedAt, ratedAt = 9_000L),
        )
    }

    @Test
    fun `only watched or dropped unrated titles are eligible`() {
        val all = listOf(
            candidate(1, status = TitleStatus.WATCHED),
            candidate(2, status = TitleStatus.DROPPED),
            candidate(3, status = TitleStatus.WATCHING),
            candidate(4, status = TitleStatus.AWAITING),
            candidate(5, status = TitleStatus.PLANNED),
            candidate(6, status = TitleStatus.POSTPONED),
            candidate(7, status = TitleStatus.WATCHED, rating = 7),
            candidate(8, status = TitleStatus.DROPPED, rating = 0),
            candidate(9, status = null),
        )

        assertEquals(setOf(1L, 2L), TasteRotationRules.eligible(all).map { it.titleId }.toSet())
    }

    @Test
    fun `next title excludes the just shown title when alternatives exist`() {
        val all = listOf(candidate(1), candidate(2), candidate(3))

        (0..20).forEach { seed ->
            val picked =
                checkNotNull(TasteRotationRules.nextCandidate(all, justShownTitleId = 1, random = Random(seed)))
            assertTrue(picked.titleId != 1L, "picked just shown title with seed $seed")
        }
        assertEquals(
            TasteRotationRules.nextCandidate(all, justShownTitleId = 1, random = Random(7)),
            TasteRotationRules.nextCandidate(all, justShownTitleId = 1, random = Random(7)),
        )
    }

    @Test
    fun `the only eligible title can return after its card`() {
        val only = candidate(5)
        val all = listOf(only, candidate(6, status = TitleStatus.WATCHING))

        assertEquals(only, TasteRotationRules.nextCandidate(all, justShownTitleId = 5, random = Random(1)))
    }

    @Test
    fun `no eligible candidates means no next title`() {
        assertNull(TasteRotationRules.nextCandidate(emptyList(), justShownTitleId = null, random = Random(1)))
        assertNull(
            TasteRotationRules.nextCandidate(
                listOf(candidate(1, status = TitleStatus.WATCHING), candidate(2, rating = 8)),
                justShownTitleId = null,
                random = Random(1),
            ),
        )
    }

    @Test
    fun `a genre statement matches the title media type and genre`() {
        val title = candidate(1, mediaType = MediaType.MOVIE, genres = setOf(28))
        val common = statement(1)
        val movieAction = statement(2, genreKeys = setOf(TasteGenreKey(MediaType.MOVIE, 28)))
        val tvAction = statement(3, genreKeys = setOf(TasteGenreKey(MediaType.TV, 28)))
        val movieComedy = statement(4, genreKeys = setOf(TasteGenreKey(MediaType.MOVIE, 35)))

        assertTrue(common.appliesTo(title))
        assertTrue(movieAction.appliesTo(title))
        assertFalse(tvAction.appliesTo(title))
        assertFalse(movieComedy.appliesTo(title))
    }

    @Test
    fun `picker chooses five statements from different properties and mixes common and genre`() {
        val title = candidate(1, genres = setOf(28))
        val movieAction = TasteGenreKey(MediaType.MOVIE, 28)
        val statements = buildList {
            (1L..4L).forEach { property -> add(statement(property * 10, propertyId = property)) }
            (5L..8L).forEach { property ->
                add(statement(property * 10, propertyId = property, genreKeys = setOf(movieAction)))
            }
            add(statement(91, propertyId = 1))
            add(statement(92, propertyId = 9, genreKeys = setOf(TasteGenreKey(MediaType.TV, 10759))))
        }
        val picker = TasteStatementPicker(Random(1234))

        val picked = picker.pick(statements, title)

        assertEquals(5, picked.size)
        assertEquals(5, picked.map { it.propertyId }.distinct().size)
        assertTrue(picked.any { it.isCommon })
        assertTrue(picked.any { !it.isCommon })
        assertTrue(picked.none { it.statementId == 92L })
        assertEquals(picked, TasteStatementPicker(Random(1234)).pick(statements, title))
        assertTrue(
            (0..20).map { seed -> TasteStatementPicker(Random(seed)).pick(statements, title) }.distinct().size > 1,
        )
    }

    @Test
    fun `picker returns fewer statements when properties are scarce`() {
        val title = candidate(1, genres = setOf(28))
        val movieAction = TasteGenreKey(MediaType.MOVIE, 28)
        val statements = listOf(
            statement(1, propertyId = 1),
            statement(2, propertyId = 1),
            statement(3, propertyId = 2, genreKeys = setOf(movieAction)),
            statement(4, propertyId = 3, genreKeys = setOf(TasteGenreKey(MediaType.TV, 28))),
        )

        val picked = TasteStatementPicker(Random(3)).pick(statements, title)

        assertEquals(setOf(1L, 2L), picked.map { it.propertyId }.toSet())
    }

    @Test
    fun `picker uses only available statements and does not require a missing kind`() {
        val common = (1L..2L).map { property -> statement(property, propertyId = property) }
        val picker = TasteStatementPicker(Random(4))

        assertEquals(2, picker.pick(common, candidate()).size)
        assertEquals(
            emptyList(),
            picker.pick(listOf(statement(9, genreKeys = setOf(TasteGenreKey(MediaType.MOVIE, 28)))), candidate()),
        )
    }
}
