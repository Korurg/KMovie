package com.github.korurg.feature.taste.ui.mapper

import com.github.korurg.feature.taste.domain.TasteSurveyCard
import com.github.korurg.feature.taste.domain.TasteSurveyStatement
import com.github.korurg.feature.taste.ui.TasteStatementUiState
import com.github.korurg.feature.taste.ui.TasteSurveyUiState

internal fun TasteSurveyCard.toUiState(): TasteSurveyUiState = TasteSurveyUiState(
    titleId = titleId,
    name = name,
    posterPath = posterPath,
    rating = rating,
    statements = statements.map { it.toUiState() },
)

internal fun TasteSurveyStatement.toUiState(): TasteStatementUiState = TasteStatementUiState(
    statementId = statementId,
    text = text,
    selected = selected,
)
