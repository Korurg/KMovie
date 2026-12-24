package com.github.korurg.feature.search.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.widgets.SkeletonBox

private const val RESULT_SKELETON_COUNT = 4
private const val RESULT_TITLE_WIDTH_FRACTION = 0.65f
private const val RESULT_SECONDARY_WIDTH_FRACTION = 0.8f

/** Placeholder row behind TMDB suggestions while the query is loading. */
@Composable
internal fun SearchSuggestionSkeletonRow(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val slots = ((maxWidth + SuggestionCardSpacing) / (SuggestionCardWidth + SuggestionCardSpacing))
            .toInt()
            .coerceAtLeast(1)
        Row(horizontalArrangement = Arrangement.spacedBy(SuggestionCardSpacing)) {
            repeat(slots) { SearchSuggestionSkeletonCard() }
        }
    }
}

@Composable
private fun SearchSuggestionSkeletonCard() {
    Column(
        modifier = Modifier.width(SuggestionCardWidth),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SkeletonBox(
            Modifier.fillMaxWidth().height(SuggestionPosterHeight),
            RoundedCornerShape(6.dp),
        )
        SkeletonBox(Modifier.fillMaxWidth().height(14.dp), RoundedCornerShape(4.dp))
        SkeletonBox(Modifier.width(90.dp).height(14.dp), RoundedCornerShape(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SkeletonBox(Modifier.width(28.dp).height(10.dp), RoundedCornerShape(4.dp))
            SkeletonBox(Modifier.width(34.dp).height(14.dp), RoundedCornerShape(7.dp))
        }
    }
}

/** Placeholder cards for Jackett results while the first page is loading. */
@Composable
internal fun SearchResultSkeletonList(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(RESULT_SKELETON_COUNT) { SearchResultSkeletonCard() }
    }
}

@Composable
private fun SearchResultSkeletonCard() {
    Surface(
        color = CardColor,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBox(
                    Modifier.fillMaxWidth(RESULT_TITLE_WIDTH_FRACTION).height(20.dp),
                    RoundedCornerShape(4.dp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SkeletonBox(Modifier.width(48.dp).height(18.dp), RoundedCornerShape(4.dp))
                    SkeletonBox(Modifier.width(64.dp).height(14.dp), RoundedCornerShape(4.dp))
                    SkeletonBox(Modifier.width(88.dp).height(14.dp), RoundedCornerShape(4.dp))
                }
                SkeletonBox(
                    Modifier.fillMaxWidth(RESULT_SECONDARY_WIDTH_FRACTION).height(14.dp),
                    RoundedCornerShape(4.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonBox(Modifier.width(56.dp).height(18.dp), RoundedCornerShape(4.dp))
                    SkeletonBox(Modifier.width(72.dp).height(18.dp), RoundedCornerShape(4.dp))
                }
            }
            SkeletonBox(
                Modifier.width(96.dp).height(40.dp),
                RoundedCornerShape(20.dp),
            )
        }
    }
}
