package com.github.korurg.feature.taste.domain

import kotlin.random.Random

/**
 * Picks up to five statements for a card.
 *
 * Statements must apply to the title, cover different properties, and mix common
 * and genre statements when both are available. Selection and order are driven by
 * the injected [random].
 */
class TasteStatementPicker(private val random: Random) {

    /** Up to five statements for [candidate], in random order. */
    fun pick(statements: Collection<TasteStatementOption>, candidate: TasteCandidate): List<TasteStatementOption> {
        val applicable = statements.filter { it.appliesTo(candidate) }
        if (applicable.isEmpty()) return emptyList()
        val selected = mutableListOf<TasteStatementOption>()
        val usedProperties = mutableSetOf<Long>()

        fun pickFrom(pool: List<TasteStatementOption>) {
            val byProperty = pool.filter { it.propertyId !in usedProperties }.groupBy { it.propertyId }
            if (byProperty.isEmpty()) return
            val propertyId = byProperty.keys.random(random)
            selected += byProperty.getValue(propertyId).random(random)
            usedProperties += propertyId
        }

        val common = applicable.filter { it.isCommon }
        val genre = applicable.filterNot { it.isCommon }
        if (common.isNotEmpty() && genre.isNotEmpty()) {
            pickFrom(common)
            pickFrom(genre)
        }
        val propertyCount = applicable.map { it.propertyId }.distinct().size
        while (selected.size < MAX_STATEMENTS && usedProperties.size < propertyCount) {
            pickFrom(applicable)
        }
        return selected.shuffled(random)
    }

    companion object {
        /** Number of statements offered by one card. */
        const val MAX_STATEMENTS: Int = 5
    }
}
