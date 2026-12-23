package com.github.korurg.feature.taste.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.widgets.Poster

private const val MAX_RATING = 10

/**
 * Stateless taste survey card: poster, title, 0–10 rating and the offered statements.
 *
 * Nothing is selected before the first rating, and every click is saved by the host.
 * Without a card the composable renders nothing.
 */
@Composable
fun TasteSurveyCard(
    state: TasteSurveyUiState,
    onStatementClick: (Long) -> Unit,
    onRatingSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.visible) return
    Surface(
        color = CardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Poster(
                posterPath = state.posterPath,
                fallbackText = state.name,
                modifier = Modifier.width(112.dp).height(168.dp),
                size = "w342",
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = state.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = localizedText("tasteSurveyRating"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RatingChips(selected = state.rating, onSelected = onRatingSelected)
                Text(
                    text = localizedText("tasteSurveyStatements"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StatementChips(statements = state.statements, onClick = onStatementClick)
            }
        }
    }
}

@Composable
private fun RatingChips(selected: Int?, onSelected: (Int) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (rating in 0..MAX_RATING) {
            FilterChip(
                selected = selected == rating,
                onClick = { onSelected(rating) },
                label = { Text(rating.toString()) },
                colors = surveyChipColors(),
            )
        }
    }
}

@Composable
private fun StatementChips(statements: List<TasteStatementUiState>, onClick: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        statements.forEach { statement ->
            FilterChip(
                selected = statement.selected,
                onClick = { onClick(statement.statementId) },
                label = { Text(statement.text, style = MaterialTheme.typography.bodySmall) },
                colors = surveyChipColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun surveyChipColors(): SelectableChipColors {
    val colors = MaterialTheme.colorScheme
    return FilterChipDefaults.filterChipColors(
        containerColor = colors.surface,
        labelColor = colors.onSurface,
        selectedContainerColor = colors.primary,
        selectedLabelColor = colors.onPrimary,
    )
}
