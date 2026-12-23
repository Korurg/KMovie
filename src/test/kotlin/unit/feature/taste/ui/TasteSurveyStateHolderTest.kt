package com.github.korurg.unit.feature.taste.ui

import com.github.korurg.feature.taste.TasteSurveyService
import com.github.korurg.feature.taste.domain.TasteSurveyCard
import com.github.korurg.feature.taste.domain.TasteSurveyStatement
import com.github.korurg.feature.taste.ui.TasteSurveyStateHolder
import com.github.korurg.unit.shared.coroutines.testUnconfinedDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TasteSurveyStateHolderTest {

    private val loadResults = ArrayDeque<TasteSurveyCard?>()
    private var loadCalls = 0
    private val ratingCalls = mutableListOf<Int>()
    private val toggledStatements = mutableListOf<Long>()
    private var ratingResult: TasteSurveyCard? = null
    private var toggleResult: TasteSurveyCard? = null

    private val service = mock<TasteSurveyService> {
        on { loadCard() } doSuspendableAnswer {
            loadCalls += 1
            loadResults.removeFirstOrNull()
        }
        on { saveRating(any()) } doSuspendableAnswer { invocation ->
            ratingCalls += invocation.getArgument<Int>(0)
            ratingResult
        }
        on { toggleStatement(any()) } doSuspendableAnswer { invocation ->
            toggledStatements += invocation.getArgument<Long>(0)
            toggleResult
        }
    }
    private val holder = TasteSurveyStateHolder(service, CoroutineScope(testUnconfinedDispatcher()))
    private val statements = listOf(
        TasteSurveyStatement(1, 10, "Хорошо, что фильм динамичный", false),
        TasteSurveyStatement(2, 20, "Жаль, что много диалогов", false),
    )

    private fun card(
        name: String = "Dune",
        rating: Int? = null,
        expiresAt: Long = System.currentTimeMillis() + 60_000,
        statements: List<TasteSurveyStatement> = this.statements,
    ) = TasteSurveyCard(1, name, "/dune.jpg", rating, expiresAt, statements)

    @Test
    fun `screen entry loads the card and repeated entry keeps it`() {
        loadResults.add(card())
        holder.onScreenEntered()

        val state = holder.state.value
        assertTrue(state.visible)
        assertEquals(1L, state.titleId)
        assertEquals("Dune", state.name)
        assertEquals("/dune.jpg", state.posterPath)
        assertNull(state.rating)
        assertEquals(statements.map { it.text }, state.statements.map { it.text })

        holder.onScreenEntered()
        assertEquals(1, loadCalls)
    }

    @Test
    fun `rating and statement clicks save and show the updated card`() {
        loadResults.add(card())
        holder.onScreenEntered()

        ratingResult = card(rating = 7)
        holder.onRatingSelected(7)
        assertEquals(listOf(7), ratingCalls)
        assertEquals(7, holder.state.value.rating)

        toggleResult = card(
            rating = 7,
            statements = listOf(statements[0].copy(selected = true), statements[1]),
        )
        holder.onStatementToggled(10)
        assertEquals(listOf(10L), toggledStatements)
        assertTrue(holder.state.value.statements.first().selected)
    }

    @Test
    fun `no card hides the survey`() {
        loadResults.add(null)
        holder.onScreenEntered()

        assertFalse(holder.state.value.visible)
        assertTrue(holder.state.value.statements.isEmpty())
    }

    @Test
    fun `failed save hides the active card`() {
        loadResults.add(card())
        holder.onScreenEntered()
        ratingResult = null
        holder.onRatingSelected(5)

        assertFalse(holder.state.value.visible)
        assertEquals(listOf(5), ratingCalls)
    }

    @Test
    fun `language change reloads the card`() {
        loadResults.add(card(name = "Дюна"))
        loadResults.add(card(name = "Dune"))
        holder.onScreenEntered()
        assertEquals("Дюна", holder.state.value.name)

        holder.onLanguageChanged()

        assertEquals(2, loadCalls)
        assertEquals("Dune", holder.state.value.name)
    }

    @Test
    fun `window expiry reloads the card`() = runBlocking {
        loadResults.add(card(expiresAt = System.currentTimeMillis() + 80))
        loadResults.add(null)
        holder.onScreenEntered()
        assertTrue(holder.state.value.visible)

        withTimeout(2_000) { holder.state.first { !it.visible } }

        assertEquals(2, loadCalls)
    }
}
