package com.github.korurg.feature.taste.domain

import com.github.korurg.shared.status.TitleStatus
import kotlin.random.Random

/** Pure rules for the survey title pool and the next card's title. */
object TasteRotationRules {

    private val ELIGIBLE_STATUSES = setOf(TitleStatus.WATCHED, TitleStatus.DROPPED)

    /** Only watched or dropped titles without a rating may appear. */
    fun isEligible(candidate: TasteCandidate): Boolean {
        val status = candidate.status ?: return false
        return status in ELIGIBLE_STATUSES && candidate.rating == null
    }

    /** Eligible titles from [candidates], in their original order. */
    fun eligible(candidates: Collection<TasteCandidate>): List<TasteCandidate> = candidates.filter(::isEligible)

    /**
     * Picks the next title at random, excluding [justShownTitleId] when another
     * eligible title exists.
     */
    fun nextCandidate(
        candidates: Collection<TasteCandidate>,
        justShownTitleId: Long?,
        random: Random,
    ): TasteCandidate? {
        val eligible = eligible(candidates)
        if (eligible.isEmpty()) return null
        val alternatives = eligible.filterNot { it.titleId == justShownTitleId }
        return alternatives.ifEmpty { eligible }.random(random)
    }
}
