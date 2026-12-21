package com.github.korurg.feature.search.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.search.domain.SearchSuggestion
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.widgets.Poster
import com.github.korurg.ui.widgets.RatingBadge

/**
 * TMDB suggestions on the home screen: a single row of poster cards while collapsed,
 * with a poster-sized "Show all" tile when the results do not fit, and a wrapping
 * grid of the same cards after expanding.
 */
@Composable
internal fun SearchSuggestionPosterGrid(
    query: String,
    suggestions: List<SearchSuggestion>,
    onOpen: (SearchSuggestion) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (suggestions.isEmpty()) return
    var expanded by remember(query) { mutableStateOf(false) }
    if (expanded) {
        FlowRow(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(CARD_SPACING),
            verticalArrangement = Arrangement.spacedBy(CARD_SPACING),
        ) {
            suggestions.forEach { suggestion ->
                SuggestionPosterCard(suggestion = suggestion, onOpen = { onOpen(suggestion) })
            }
        }
        return
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val slots = ((maxWidth + CARD_SPACING) / (CARD_WIDTH + CARD_SPACING)).toInt().coerceAtLeast(1)
        val layout = searchSuggestionRowLayout(suggestions, slots)
        Row(horizontalArrangement = Arrangement.spacedBy(CARD_SPACING)) {
            layout.visible.forEach { suggestion ->
                SuggestionPosterCard(suggestion = suggestion, onOpen = { onOpen(suggestion) })
            }
            if (layout.showAll) {
                ShowAllPosterTile(onClick = { expanded = true })
            }
        }
    }
}

@Composable
private fun SuggestionPosterCard(suggestion: SearchSuggestion, onOpen: () -> Unit) {
    Column(
        modifier = Modifier.width(CARD_WIDTH).clickable(onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Poster(
            posterPath = suggestion.posterPath,
            fallbackText = suggestion.title,
            modifier = Modifier.fillMaxWidth().height(POSTER_HEIGHT),
            size = "w342",
        )
        Text(
            text = suggestion.title,
            style = MaterialTheme.typography.bodySmall,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            suggestion.releaseYear?.let { year ->
                Text(
                    text = year.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RatingBadge(suggestion.voteAverage)
        }
    }
}

@Composable
private fun ShowAllPosterTile(onClick: () -> Unit) {
    Surface(
        color = CardColor,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.width(CARD_WIDTH).height(POSTER_HEIGHT).clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = localizedText("showAll"),
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private val CARD_WIDTH = 128.dp
private val POSTER_HEIGHT = 192.dp
private val CARD_SPACING = 10.dp
