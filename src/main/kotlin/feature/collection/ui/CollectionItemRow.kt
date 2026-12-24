package com.github.korurg.feature.collection.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.shared.media.MediaType
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.widgets.MediaBadge
import com.github.korurg.ui.widgets.Poster
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy")

/** One collection item in the list view: poster, details, progress and actions. */
@Composable
internal fun CollectionItemRow(item: CollectionItemUiState, canPlay: Boolean, actions: CollectionItemActions) {
    Surface(
        color = CardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().clickable(onClick = actions.onOpen),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Same size as the home poster rail, so a title already seen there is
            // served from the on-disk and decoded caches instead of downloaded again.
            Poster(
                posterPath = item.posterPath,
                fallbackText = item.name,
                modifier = Modifier.width(64.dp).height(96.dp),
            )
            ItemDetails(item, Modifier.weight(1f))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CollectionItemMenu(item = item, canPlay = canPlay, actions = actions)
                Button(
                    onClick = actions.onContinue,
                    enabled = canPlay && item.hasHistory,
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(localizedText("continueWatching"))
                }
            }
        }
    }
}

@Composable
private fun ItemDetails(item: CollectionItemUiState, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = item.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        ItemMeta(item)
        episodeText(item)?.let { episode ->
            Text(
                text = episode,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.durationSeconds > 0) {
            LinearProgressIndicator(
                progress = {
                    (item.positionSeconds.toFloat() / item.durationSeconds).coerceIn(0f, 1f)
                },
                modifier = Modifier.fillMaxWidth().height(4.dp),
            )
        }
        activityDate(item.lastActivityAt)?.let { date ->
            Text(
                text = date,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ItemMeta(item: CollectionItemUiState) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MediaBadge(item.mediaType)
        item.releaseYear?.let { year ->
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (item.favorite) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = localizedText("collectionFavorite"),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun episodeText(item: CollectionItemUiState): String? {
    val parts = mutableListOf<String>()
    if (item.mediaType == MediaType.TV && item.totalEpisodes > 0) {
        parts += localizedText(
            "seasonEpisodesCount",
            "available" to item.watchedEpisodes,
            "total" to item.totalEpisodes,
        )
    }
    val season = item.lastSeasonNumber
    val episode = item.lastEpisodeNumber
    if (season != null && episode != null) {
        parts += localizedText("homeSeasonEpisode", "season" to season, "episode" to episode)
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

private fun activityDate(millis: Long): String? {
    if (millis <= 0) return null
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(DATE_FORMATTER)
}
