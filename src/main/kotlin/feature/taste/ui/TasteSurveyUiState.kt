package com.github.korurg.feature.taste.ui

/** Immutable snapshot of the taste survey card on the home screen. */
data class TasteSurveyUiState(
    /** Title identifier, or `null` when no card is shown. */
    val titleId: Long? = null,
    /** Localized title name. */
    val name: String = "",
    /** TMDB poster path. */
    val posterPath: String? = null,
    /** Selected rating from 0 to 10, or `null` before the first rating. */
    val rating: Int? = null,
    /** Offered statements in slot order. */
    val statements: List<TasteStatementUiState> = emptyList(),
) {
    /** Whether there is a card to render. */
    val visible: Boolean get() = titleId != null
}
