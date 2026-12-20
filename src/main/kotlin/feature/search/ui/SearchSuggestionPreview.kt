package com.github.korurg.feature.search.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.search.domain.SearchSuggestion
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.MediaBadge
import com.github.korurg.ui.widgets.Poster
import com.github.korurg.ui.widgets.RatingBadge

/** Preview of the suggestion under the cursor. */
@Composable
fun SearchSuggestionPreview(suggestion: SearchSuggestion, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SuggestionPreviewHeader(suggestion)
            SuggestionPreviewOverview(suggestion)
            SuggestionPreviewOpen(onOpen)
        }
    }
}

@Composable
private fun SuggestionPreviewHeader(suggestion: SearchSuggestion) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Poster(
            posterPath = suggestion.posterPath,
            fallbackText = null,
            modifier = Modifier.size(width = 110.dp, height = 158.dp),
            size = "w185",
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = suggestion.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            suggestion.originalTitle?.takeIf { it != suggestion.title }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MediaBadge(suggestion.type)
                suggestion.releaseYear?.let {
                    Text(
                        text = it.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                RatingBadge(suggestion.voteAverage)
            }
        }
    }
}

@Composable
private fun SuggestionPreviewOverview(suggestion: SearchSuggestion) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = suggestion.overview.ifBlank { localizedText("tmdbNoOverview") },
        style = MaterialTheme.typography.bodyMedium,
        color = if (suggestion.overview.isBlank()) colors.onSurfaceVariant else colors.onSurface,
    )
}

@Composable
private fun SuggestionPreviewOpen(onOpen: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Spacer(Modifier.width(0.dp))
        Button(onClick = onOpen) {
            Text(localizedText("tmdbOpenTitle"))
        }
    }
}

/** Placeholder for the panel before the user points at a row. */
@Composable
fun SearchSuggestionPreviewHint(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = Color.Transparent,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = localizedText("tmdbPreviewTitle"),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
            )
            Text(
                text = localizedText("tmdbPreviewHint"),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
