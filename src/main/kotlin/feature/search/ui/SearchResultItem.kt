package com.github.korurg.feature.search.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.recommendation.domain.ReleaseEvaluation
import com.github.korurg.feature.recommendation.ui.ReleaseBestBadge
import com.github.korurg.feature.recommendation.ui.ReleaseMetrics
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.ui.formatDuration
import com.github.korurg.ui.formatSize
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.theme.SuccessColor

/** One result in the search list; a click opens the full detail screen. */
@Composable
fun SearchResultItem(
    result: SearchResult,
    adding: Boolean,
    onClick: () -> Unit,
    onWatch: () -> Unit,
    evaluation: ReleaseEvaluation? = null,
    isBest: Boolean = false,
) {
    Surface(
        color = CardColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = result.title ?: localizedText("untitled"),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isBest) ReleaseBestBadge()
                }
                ResultMeta(result)
                evaluation?.let { ReleaseMetrics(it) }
                if (result.audio.isNotEmpty()) {
                    VoiceTags(result.audio)
                }
            }
            Box(contentAlignment = Alignment.TopCenter) {
                Button(
                    onClick = onWatch,
                    enabled = !adding && result.torrentLink != null,
                ) {
                    if (adding) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(localizedText("watch"))
                }
            }
        }
    }
}

@Composable
private fun VoiceTags(audio: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        audio.forEach { voice ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    text = voice,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun ResultMeta(result: SearchResult) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (result.quality != VideoQuality.UNKNOWN) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Text(
                        text = qualityLabel(result.quality),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            result.size?.let {
                Text(
                    text = formatSize(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            result.tracker?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val secondary = buildList {
            val categories = result.categories.map { categoryLabel(it) }
            if (categories.isNotEmpty()) add(categories.joinToString())
            if (result.seasons.isNotEmpty()) {
                add("${localizedText("seasons")}: ${result.seasons.joinToString()}")
            }
            val avgLabel = localizedText("avgEpisode")
            result.avgEpisodeSeconds?.let { add("$avgLabel ${formatDuration(it)}") }
            val totalLabel = localizedText("totalTime")
            result.totalSeconds?.let { add("$totalLabel ${formatDuration(it)}") }
        }
        if (secondary.isNotEmpty()) {
            Text(
                text = secondary.joinToString("  ·  "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PeerStats(result.seeders, result.peers)
    }
}

@Composable
private fun PeerStats(seeders: Long?, peers: Long?) {
    if (seeders == null && peers == null) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (seeders != null) {
            Icon(
                imageVector = Icons.Filled.ArrowUpward,
                contentDescription = localizedText("seedersShort"),
                tint = SuccessColor,
                modifier = Modifier.size(14.dp),
            )
            Text(seeders.toString(), style = MaterialTheme.typography.bodyMedium, color = SuccessColor)
        }
        if (peers != null) {
            Icon(
                imageVector = Icons.Filled.ArrowDownward,
                contentDescription = localizedText("peersShort"),
                tint = Color(0xFFE57373),
                modifier = Modifier.size(14.dp),
            )
            Text(peers.toString(), style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE57373))
        }
    }
}
