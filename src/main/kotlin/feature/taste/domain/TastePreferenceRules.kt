package com.github.korurg.feature.taste.domain

/**
 * Normalizes raw preference scores into `[-1; 1]` with shrinkage by the number of
 * answers: `preference = score / (MAX_DELTA * (answers + shrinkK))`.
 */
object TastePreferenceRules {
    /** Maximum absolute statement delta. */
    const val MAX_DELTA: Int = 2

    /** Prior weight of a neutral opinion before enough answers accumulate. */
    const val SHRINK_K: Int = 5

    /** Normalized preference in `[-1; 1]`; no answers means a neutral zero. */
    fun normalize(score: Int, answersCount: Int, shrinkK: Int = SHRINK_K): Double {
        if (answersCount <= 0) return 0.0
        val denominator = MAX_DELTA * (answersCount + shrinkK)
        return (score.toDouble() / denominator).coerceIn(-1.0, 1.0)
    }
}
