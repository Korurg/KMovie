package com.github.korurg.feature.torrents.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.domain.TORRENT_PROGRESS_COMPLETE
import com.github.korurg.feature.torrserver.domain.TorrentState
import com.github.korurg.feature.torrserver.magnetLink
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.shared.torrent.isVideo
import com.github.korurg.ui.MagnetCopyButton
import com.github.korurg.ui.formatDuration
import com.github.korurg.ui.formatSize
import com.github.korurg.ui.formatSpeed
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.theme.PosterPlaceholderEnd
import com.github.korurg.ui.theme.PosterPlaceholderStart
import com.github.korurg.ui.theme.SuccessColor

private const val HASH_PREFIX_LENGTH = 8
private const val HASH_SUFFIX_LENGTH = 4

/**
 * One torrent in the list, laid out like the mockup: a poster badge, title and
 * meta on the left, state and speeds on the right, then the progress bar with a
 * caption and a row of details and actions.
 *
 * The whole card toggles the file list; the action buttons stop the click from
 * reaching it, so removing a torrent does not also expand it.
 *
 * [tracker] and [quality] come from the database: TorrServer does not report them.
 */
@Composable
fun TorrentCard(torrent: TorrentStatus, state: TorrentCardUiState, actions: TorrentCardActions) {
    Surface(
        color = CardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().clickable(onClick = actions.onToggle),
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TorrentCardHeader(torrent, state.quality, state.tracker, state.addedAgo)
            TorrentProgress(torrent)
            TorrentCardActionsRow(torrent, state.expanded, actions.onToggle, actions.onRemove, actions.onDrop)
            if (state.expanded) QueuedFiles(torrent, state.progressByPath, actions.onPlay)
        }
    }
}

@Composable
private fun TorrentCardHeader(torrent: TorrentStatus, quality: String?, tracker: String?, addedAgo: String?) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        PosterBadge(quality)
        Column(Modifier.weight(1f)) {
            Text(
                text = torrent.displayTitle,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append(tracker ?: torrent.category.ifBlank { localizedText("unknown") })
                    append(" · ")
                    append(formatSize(torrent.torrentSize))
                    append(" · ")
                    append(torrent.hash.take(HASH_PREFIX_LENGTH))
                        .append('…')
                        .append(torrent.hash.takeLast(HASH_SUFFIX_LENGTH))
                    if (addedAgo != null) {
                        append(" · ")
                        append(addedAgo)
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            StateBadge(torrent)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Metric(
                    icon = Icons.Default.ArrowDownward,
                    text = formatSpeed(torrent.downloadSpeed),
                    tint = SuccessColor,
                )
                Metric(
                    icon = Icons.Default.ArrowUpward,
                    text = formatSpeed(torrent.uploadSpeed),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** Poster stand-in: the mockup fades a gradient with the quality label. */
@Composable
private fun PosterBadge(quality: String?) {
    Box(
        modifier = Modifier
            .size(width = 32.dp, height = 42.dp)
            .background(
                brush = Brush.linearGradient(listOf(PosterPlaceholderStart, PosterPlaceholderEnd)),
                shape = RoundedCornerShape(5.dp),
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Text(
            text = quality ?: "?",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            modifier = Modifier.padding(bottom = 3.dp),
        )
    }
}

@Composable
private fun TorrentProgress(torrent: TorrentStatus) {
    val progress = torrent.progress
    when {
        progress != null -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.weight(1f).height(5.dp),
                color = if (progress >= TORRENT_PROGRESS_COMPLETE) {
                    SuccessColor
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            Text(
                text = progressCaption(torrent, progress),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        torrent.state == TorrentState.GETTING_INFO ->
            LinearProgressIndicator(Modifier.fillMaxWidth().height(5.dp))
    }
}

@Composable
private fun progressCaption(torrent: TorrentStatus, progress: Float): String {
    val percent = (progress * 100).toInt()
    return when (torrent.state) {
        TorrentState.WORKING, TorrentState.IN_DB ->
            if (progress >= TORRENT_PROGRESS_COMPLETE) {
                "${localizedText("ready")} · 100%"
            } else {
                "$percent% · ${formatSize(torrent.loadedSize)} / ${formatSize(torrent.torrentSize)}"
            }

        TorrentState.GETTING_INFO, TorrentState.ADDED -> localizedText("torrentStateMetadata")

        else -> "$percent%"
    }
}

@Composable
private fun TorrentCardActionsRow(
    torrent: TorrentStatus,
    expanded: Boolean,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
    onDrop: () -> Unit,
) {
    val fileCount = torrent.allFiles.size
    val magnet = magnetLink(torrent.hash, torrent.displayTitle)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "${localizedText("seeders")} ${torrent.connectedSeeders} · " +
                "${localizedText("peers")} ${torrent.activePeers}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (fileCount > 0) {
            Text(
                text = "${localizedText("files")} $fileCount",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.weight(1f))
        if (magnet != null) {
            MagnetCopyButton(magnet, modifier = Modifier.size(26.dp), iconSize = 16.dp)
        }
        if (fileCount > 0) {
            IconButton(onClick = onToggle, modifier = Modifier.size(26.dp)) {
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = localizedText("files"),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        IconButton(
            onClick = onDrop,
            modifier = Modifier.size(26.dp),
            enabled = torrent.state != TorrentState.IN_DB,
        ) {
            Icon(
                Icons.Default.Eject,
                contentDescription = localizedText("torrentDrop"),
                modifier = Modifier.size(16.dp),
            )
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(26.dp)) {
            Icon(
                Icons.Default.Delete,
                contentDescription = localizedText("remove"),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun QueuedFiles(torrent: TorrentStatus, progressByPath: Map<String, Int>, onPlay: (TorrentFile) -> Unit) {
    val files = torrent.allFiles
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    if (files.isEmpty()) {
        Text(
            text = localizedText("torrentFilesUnavailable"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    files.forEach { file ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(
                Icons.Default.Movie,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = file.path,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            progressByPath[file.path]?.takeIf { it > 0 }?.let { seconds ->
                Text(
                    text = formatDuration(seconds.toLong()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = formatSize(file.length),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (file.isVideo()) {
                IconButton(onClick = { onPlay(file) }, modifier = Modifier.size(26.dp)) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = localizedText("watch"),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Metric(icon: ImageVector, text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(11.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = tint,
        )
    }
}
