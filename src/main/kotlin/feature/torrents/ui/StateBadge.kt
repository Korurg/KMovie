package com.github.korurg.feature.torrents.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.torrents.domain.TORRENT_ITEM_PROGRESS_COMPLETE
import com.github.korurg.feature.torrents.domain.TorrentItem
import com.github.korurg.feature.torrents.domain.TorrentItemState
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.StateDownloadingColor
import com.github.korurg.ui.theme.StatePreparingColor
import com.github.korurg.ui.theme.SuccessColor

/** Colored label with the torrent state. */
@Composable
fun StateBadge(torrent: TorrentItem) {
    val (label, color) = when (torrent.state) {
        TorrentItemState.WORKING -> if ((torrent.progress ?: 0f) >= TORRENT_ITEM_PROGRESS_COMPLETE) {
            localizedText("torrentStateSeeding") to SuccessColor
        } else {
            localizedText("torrentStateDownloading") to StateDownloadingColor
        }

        TorrentItemState.GETTING_INFO, TorrentItemState.ADDED ->
            localizedText("torrentStateMetadata") to StatePreparingColor

        TorrentItemState.PRELOAD -> localizedText("torrentStatePreload") to StateDownloadingColor

        TorrentItemState.CLOSED -> localizedText("torrentStateError") to MaterialTheme.colorScheme.error

        TorrentItemState.IN_DB ->
            localizedText("torrentStateInDb") to MaterialTheme.colorScheme.onSurfaceVariant

        TorrentItemState.UNKNOWN -> torrent.statString to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = color.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
