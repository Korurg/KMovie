package com.github.korurg.ui.tmdb

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.ui.localizedText

/**
 * Header of the title card: poster, names, rating, genres and the action buttons.
 *
 * It is the same header for a metadata-rich title and for one that is only a release:
 * the blocks that have no value are skipped instead of showing an empty slot, so the
 * hero of a Jackett-only series is simply shorter, not broken.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TitleHero(
    card: TitleCard,
    action: HeroAction?,
    onWatch: () -> Unit,
    watching: Boolean,
    stopped: com.github.korurg.feature.episodes.domain.EpisodeRef? = null,
    extraAction: Pair<String, () -> Unit>? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color(0xFF243342),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth().widthIn(max = CardMaxWidth),
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            TmdbPoster(
                posterPath = card.posterPath,
                fallbackText = card.releaseYear?.toString() ?: card.title.take(1),
                modifier = Modifier.size(CardPosterWidth, CardPosterHeight),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    card.voteAverage?.let { RatingBadge(it) }
                }
                // The original name is second only when it adds something: for many
                // localized titles it is the same word in Latin letters.
                card.originalTitle?.takeIf { it != card.title }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MediaBadge(card.mediaType)
                    MetaLine(
                        listOf(
                            card.releaseYear?.toString(),
                            card.runtimeLabel(),
                            card.releasesLabel(),
                        )
                    )
                }
                if (card.genres.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        card.genres.forEach { GenrePill(it) }
                    }
                }
                card.tagline?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                card.overview?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                stopped?.let { ref ->
                    Text(
                        text = if (ref.episode != null) {
                            localizedText("titleStoppedAt")
                                .replace("{season}", ref.season.toString())
                                .replace("{episode}", ref.episode.toString())
                        } else {
                            localizedText("titleStoppedAtSeason")
                                .replace("{season}", ref.season.toString())
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                action?.let {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Button(onClick = onWatch, enabled = !watching) {
                            if (watching) {
                                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(localizedText(it.labelKey))
                        }
                        extraAction?.let { (label, onClick) ->
                            TextButton(onClick = onClick) { Text(label) }
                        }
                    }
                }
            }
        }
    }
}

/** What the primary button does: a film presses Watch, a series resumes an episode. */
data class HeroAction(val labelKey: String)

/** `44–57 min` for a series, `166 min` for a film, nothing when unknown. */
private fun TitleCard.runtimeLabel(): String? {
    val minutes = runtimeMinutes ?: return null
    val hours = minutes / 60
    val rest = minutes % 60
    return if (hours > 0) "${hours}h ${rest}m" else "${rest}m"
}

private fun TitleCard.releasesLabel(): String? = null
