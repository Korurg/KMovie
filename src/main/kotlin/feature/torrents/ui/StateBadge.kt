package com.github.korurg.feature.torrents.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.domain.TORRENT_PROGRESS_COMPLETE
import com.github.korurg.feature.torrserver.domain.TorrentState
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.StateDownloadingColor
import com.github.korurg.ui.theme.StatePreparingColor
import com.github.korurg.ui.theme.SuccessColor

/** Colored label with the torrent state. */
@Composable
fun StateBadge(torrent: TorrentStatus) {
    val (label, color) = when (torrent.state) {
        TorrentState.WORKING -> if ((torrent.progress ?: 0f) >= TORRENT_PROGRESS_COMPLETE) {
            localizedText("torrentStateSeeding") to SuccessColor
        } else {
            localizedText("torrentStateDownloading") to StateDownloadingColor
        }

        TorrentState.GETTING_INFO, TorrentState.ADDED ->
            localizedText("torrentStateMetadata") to StatePreparingColor

        TorrentState.PRELOAD -> localizedText("torrentStatePreload") to StateDownloadingColor

        TorrentState.CLOSED -> localizedText("torrentStateError") to MaterialTheme.colorScheme.error

        TorrentState.IN_DB ->
            localizedText("torrentStateInDb") to MaterialTheme.colorScheme.onSurfaceVariant

        TorrentState.UNKNOWN -> torrent.statString to MaterialTheme.colorScheme.onSurfaceVariant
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
