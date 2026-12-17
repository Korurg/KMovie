package com.github.korurg.ui.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.title.ui.labelKey
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.shared.media.MediaType
import com.github.korurg.ui.Tooltip
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.RatingStarColor
import com.github.korurg.ui.theme.TmdbBadgeBackground
import com.github.korurg.ui.theme.TmdbBadgeTextColor
import java.util.Locale

/**
 * One row of the TMDB suggestion list: poster, name and one metadata line.
 *
 * The card is wide and short, so everything the eye compares across rows — type, year
 * and rating — sits on a single line under the name instead of being spread to the
 * far edge. The original title is only shown when it differs from the localized one,
 * and the full name is in a tooltip because the row truncates it.
 */
@Composable
fun TmdbSuggestionRow(title: TmdbTitle, onOpen: () -> Unit, onHover: () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    // One interaction source drives both the ripple-less click and the hover tint,
    // so the highlighted area is exactly the clickable one.
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    LaunchedEffect(hovered) {
        if (hovered) onHover()
    }
    Surface(
        color = if (hovered) colors.surfaceVariant else Color.Transparent,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = interactions,
                    indication = null,
                    onClick = onOpen,
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Poster(
                posterPath = title.posterPath,
                fallbackText = null,
                modifier = Modifier.size(width = 60.dp, height = 86.dp),
                size = "w185",
            )
            SuggestionRowDetails(title)
        }
    }
}

@Composable
private fun RowScope.SuggestionRowDetails(title: TmdbTitle) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Tooltip(title.title) {
            Text(
                text = title.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // The original name is second only when it adds something: for many
        // localized titles it is the same word in Latin letters.
        title.originalTitle?.takeIf { it != title.title }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MediaBadge(title.type)
            title.releaseYear?.let {
                Text(
                    text = it.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            RatingBadge(title.voteAverage)
        }
    }
}

/** "Film" / "Series" tag. Series is tinted blue, as in the mockup. */
@Composable
fun MediaBadge(type: MediaType) {
    val isTv = type == MediaType.TV
    Surface(
        color = if (isTv) TmdbBadgeBackground else MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.extraSmall,
    ) {
        Text(
            text = localizedText(type.labelKey()),
            style = MaterialTheme.typography.labelSmall,
            color = if (isTv) TmdbBadgeTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

/** TMDB rating; hidden when nobody voted, because "0.0" reads as a bad film. */
@Composable
fun RatingBadge(voteAverage: Double) {
    if (voteAverage <= 0.0) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = RatingStarColor,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = String.format(Locale.ROOT, "%.1f", voteAverage),
            style = MaterialTheme.typography.labelMedium,
            color = RatingStarColor,
        )
    }
}

/** A genre pill, used by the item view. */
@Composable
fun GenrePill(name: String) {
    Surface(
        color = Color.Transparent,
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp),
        )
    }
}
