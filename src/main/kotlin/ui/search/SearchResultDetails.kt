package com.github.korurg.ui.search

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.jackett.domain.MediaTrack
import com.github.korurg.jackett.domain.SearchResult
import com.github.korurg.jackett.domain.VideoQuality
import com.github.korurg.ui.formatDuration
import com.github.korurg.ui.formatSize
import com.github.korurg.ui.localizedText

/**
 * Full detail view of a search result. It replaces the result list in place:
 * the search screen stays composed, so the query, filters and scroll position
 * survive coming back here.
 */
@Composable
fun SearchResultDetails(
    result: SearchResult,
    adding: Boolean,
    onWatch: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = localizedText("back"))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = result.title ?: localizedText("untitled"),
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                result.originalName?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Button(onClick = onWatch, enabled = !adding && result.torrentLink != null) {
                if (adding) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(localizedText("watch"))
            }
        }

        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionTitle(localizedText("generalInfo"))
                DetailsCard {
                    DetailRow(localizedText("quality"), qualityText(result.quality))
                    result.size?.let { DetailRow(localizedText("size"), formatSize(it)) }
                    result.sizeName?.let { DetailRow(localizedText("sizeName"), it) }
                    result.releaseYear?.let { DetailRow(localizedText("year"), it.toString()) }
                    result.tracker?.let { DetailRow(localizedText("tracker"), it) }
                    result.publishDate?.let { DetailRow(localizedText("published"), it) }
                    if (result.categories.isNotEmpty()) {
                        DetailRow(localizedText("categories"), result.categories.joinToString())
                    }
                    result.seeders?.let { DetailRow(localizedText("seeders"), it.toString()) }
                    result.peers?.let { DetailRow(localizedText("peers"), it.toString()) }
                    if (result.seasons.isNotEmpty()) {
                        DetailRow(localizedText("seasons"), result.seasons.joinToString())
                    }
                    if (result.episodeCount > 0) {
                        DetailRow(localizedText("episodes"), result.episodeCount.toString())
                    }
                    result.avgEpisodeSeconds?.let { DetailRow(localizedText("avgEpisode"), formatDuration(it)) }
                    result.totalSeconds?.let { DetailRow(localizedText("totalTime"), formatDuration(it)) }
                }

                result.torrentLink?.let { link ->
                    SectionTitle(localizedText("torrentLink"))
                    Surface(
                        color = Color(0xFF243342),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = link,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (result.audio.isNotEmpty()) {
                    SectionTitle(localizedText("audio"))
                    DetailsCard {
                        result.audio.forEach { voice -> DetailRow("", voice) }
                    }
                }
                if (result.videoTracks.isNotEmpty() || result.audioTracks.isNotEmpty()) {
                    SectionTitle(localizedText("mediaTracks"))
                    DetailsCard {
                        result.videoTracks.forEach { TrackRow(it) }
                        result.audioTracks.forEach { TrackRow(it) }
                    }
                }
                if (result.torrentLink == null) {
                    Callout(localizedText("noTorrentLink"))
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun Callout(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun DetailsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = Color(0xFF243342),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.Top) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(140.dp)
            )
        }
        Text(text = value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TrackRow(track: MediaTrack) {
    val parts = buildList {
        track.codec?.let { add(it) }
        if (track.width != null && track.height != null) add("${track.width}×${track.height}")
        track.language?.let { add(it) }
        track.channels?.let { add("$it ch") }
        track.durationSeconds?.let { add(formatDuration(it)) }
    }
    Text(
        text = buildString {
            append(if (track.kind == "video") localizedText("video") else localizedText("audio"))
            if (track.title != null) append(" · ").append(track.title)
            if (parts.isNotEmpty()) append(" · ").append(parts.joinToString(" · "))
        },
        style = MaterialTheme.typography.bodySmall,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun qualityText(quality: VideoQuality): String = when (quality) {
    VideoQuality.P720 -> "720p"
    VideoQuality.P1080 -> "1080p"
    VideoQuality.P2160 -> "2160p"
    VideoQuality.UNKNOWN -> localizedText("unknown")
}
