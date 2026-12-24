package com.github.korurg.feature.search.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
    AnimatedContent(
        targetState = expanded,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            (
                fadeIn(tween(GRID_ANIMATION_MILLIS)) +
                    slideInVertically(tween(GRID_ANIMATION_MILLIS)) { height -> height / GRID_SLIDE_DIVISOR }
                ) togetherWith (
                fadeOut(tween(GRID_FAST_ANIMATION_MILLIS)) +
                    slideOutVertically(tween(GRID_FAST_ANIMATION_MILLIS)) { height -> -height / GRID_SLIDE_DIVISOR }
                )
        },
        label = "suggestionGrid",
    ) { isExpanded ->
        if (isExpanded) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SuggestionCardSpacing),
                verticalArrangement = Arrangement.spacedBy(SuggestionCardSpacing),
            ) {
                suggestions.forEach { suggestion ->
                    SuggestionPosterCard(suggestion = suggestion, onOpen = { onOpen(suggestion) })
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val slots = ((maxWidth + SuggestionCardSpacing) / (SuggestionCardWidth + SuggestionCardSpacing))
                    .toInt()
                    .coerceAtLeast(1)
                val layout = searchSuggestionRowLayout(suggestions, slots)
                Row(horizontalArrangement = Arrangement.spacedBy(SuggestionCardSpacing)) {
                    layout.visible.forEach { suggestion ->
                        SuggestionPosterCard(suggestion = suggestion, onOpen = { onOpen(suggestion) })
                    }
                    if (layout.showAll) {
                        ShowAllPosterTile(onClick = { expanded = true })
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionPosterCard(suggestion: SearchSuggestion, onOpen: () -> Unit) {
    Column(
        modifier = Modifier.width(SuggestionCardWidth).clickable(onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Poster(
            posterPath = suggestion.posterPath,
            fallbackText = suggestion.title,
            modifier = Modifier.fillMaxWidth().height(SuggestionPosterHeight),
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
        modifier = Modifier.width(SuggestionCardWidth).height(SuggestionPosterHeight).clickable(onClick = onClick),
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

internal val SuggestionCardWidth = 128.dp
internal val SuggestionPosterHeight = 192.dp
internal val SuggestionCardSpacing = 10.dp
private const val GRID_ANIMATION_MILLIS = 240
private const val GRID_FAST_ANIMATION_MILLIS = 140
private const val GRID_SLIDE_DIVISOR = 12
