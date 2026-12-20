package com.github.korurg.ui.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.korurg.shared.media.MediaType
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.RatingStarColor
import com.github.korurg.ui.theme.TmdbBadgeBackground
import com.github.korurg.ui.theme.TmdbBadgeTextColor
import java.util.Locale

/** "Film" / "Series" tag. Series is tinted blue, as in the mockup. */
@Composable
fun MediaBadge(type: MediaType) {
    val isTv = type == MediaType.TV
    Surface(
        color = if (isTv) TmdbBadgeBackground else MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.extraSmall,
    ) {
        Text(
            text = localizedText(if (isTv) "mediaSeries" else "mediaMovie"),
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
