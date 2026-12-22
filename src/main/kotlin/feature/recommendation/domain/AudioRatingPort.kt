package com.github.korurg.feature.recommendation.domain

import com.github.korurg.shared.ranking.StudioPriority

/**
 * Audio ratings the recommender needs, as a port so the recommendation feature
 * does not depend on the audio feature directly.
 */
interface AudioRatingPort {
    /** Every known dubbing studio with its global rating. */
    fun studios(): List<StudioPriority>

    /** Studio preferred for [titleId], if one was ever chosen. */
    fun preferredStudioId(titleId: Long): Long?
}
