package com.github.korurg.feature.taste.domain

/** Taste survey card shown on the home screen. */
data class TasteSurveyCard(
    /** Title identifier. */
    val titleId: Long,
    /** Localized title name. */
    val name: String,
    /** TMDB poster path. */
    val posterPath: String?,
    /** Survey rating, or `null` when not rated. */
    val rating: Int?,
    /** When the card stops being shown. */
    val expiresAt: Long,
    /** Offered statements in slot order. */
    val statements: List<TasteSurveyStatement>,
)
