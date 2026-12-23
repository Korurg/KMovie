package com.github.korurg.feature.taste.domain

/** One statement offered on a taste survey card. */
data class TasteSurveyStatement(
    /** Card slot from 1 to 5. */
    val slot: Int,
    /** Statement identifier. */
    val statementId: Long,
    /** Statement text in the current language. */
    val text: String,
    /** Whether the user selected the statement. */
    val selected: Boolean,
)
