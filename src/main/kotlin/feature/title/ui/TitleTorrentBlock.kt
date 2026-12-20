package com.github.korurg.feature.title.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.title.domain.TitleTorrent
import com.github.korurg.feature.title.domain.titleMagnetLink
import com.github.korurg.shared.format.formatSize
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.MagnetCopyButton

private const val HASH_PREFIX_LENGTH = 8

/**
 * The torrent the library already holds for the title, folded into one row.
 *
 * It sits above the release list because it answers the question the list opens with:
 * "do I need to add anything here?" The torrent behind the open card (the one being
 * watched, else the newest) is the one the title is associated with right now; the
 * rest of the library copies are one click away in the expanded form.
 *
 * A title nobody downloaded has no block at all — the card's rule is that a section
 * with nothing to show disappears instead of standing empty.
 */
@Composable
fun TitleTorrentBlock(
    torrents: List<TitleTorrent>,
    /** Hash of the torrent the card is associated with; newest when `null`. */
    currentHash: String? = null,
    modifier: Modifier = Modifier,
) {
    if (torrents.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val current = torrents.firstOrNull { it.hash.equals(currentHash, true) } ?: torrents.first()
    val others = torrents.filter { it.hash != current.hash }

    CardSurface(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TorrentQualityRow(current)
                Text(
                    text = current.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // The magnet is the collapsed row's one action: copying it is what a user
            // does with a torrent they already have.
            titleMagnetLink(current.hash, current.title)?.let { magnet ->
                MagnetCopyButton(magnet, showLabel = true)
            }
            if (others.isNotEmpty()) {
                Text(
                    text = "+${others.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = localizedText(if (expanded) "collapse" else "expand"),
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                TorrentLine(current, current = true)
                others.forEach { TorrentLine(it, current = false) }
            }
        }
    }
}

@Composable
private fun TorrentQualityRow(current: TitleTorrent) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = localizedText("titleTorrent"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        current.quality?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** One torrent of the block: name, metadata, hash and the magnet to copy. */
@Composable
private fun TorrentLine(torrent: TitleTorrent, current: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = torrent.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (current) {
                Text(
                    text = localizedText("titleTorrentCurrent"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            titleMagnetLink(torrent.hash, torrent.title)?.let { magnet ->
                MagnetCopyButton(magnet, iconSize = 14.dp)
            }
        }
        Text(
            text = buildString {
                append(torrent.tracker ?: localizedText("unknown"))
                torrent.quality?.let { append(" · ").append(it) }
                torrent.sizeBytes?.takeIf { it > 0 }?.let { append(" · ").append(formatSize(it)) }
                append(" · ").append(torrent.hash.take(HASH_PREFIX_LENGTH)).append('…')
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = torrent.hash,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
