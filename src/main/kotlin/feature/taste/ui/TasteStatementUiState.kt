package com.github.korurg.feature.taste.ui

/** One statement offered on the taste survey card. */
data class TasteStatementUiState(
    /** Statement identifier. */
    val statementId: Long,
    /** Statement text in the current language. */
    val text: String,
    /** Whether the user selected the statement. */
    val selected: Boolean,
)
