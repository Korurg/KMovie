package com.github.korurg.feature.torrents.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.torrents.domain.TorrentItem
import com.github.korurg.feature.torrents.domain.TorrentsIntent
import com.github.korurg.feature.torrents.domain.TorrentsServerState
import com.github.korurg.feature.torrents.domain.TorrentsStats
import com.github.korurg.shared.format.formatSize
import com.github.korurg.shared.format.formatSpeed
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.SuccessColor
import org.koin.compose.koinInject

private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3_600
private const val SECONDS_PER_DAY = 86_400

/** Live torrents of TorrServer: counters, filters, list and forced removal. */
@Composable
fun TorrentsPage() {
    val stateHolder: TorrentsStateHolder = koinInject()
    val state by stateHolder.state.collectAsState()
    val actions = TorrentsActions(
        onRefresh = stateHolder::onRefresh,
        onAddMagnet = { stateHolder.onMagnetVisibilityChanged(true) },
        onQueryChanged = { query -> stateHolder.onSearchChanged(query, state.filter) },
        onFilterSelected = { filter -> stateHolder.onSearchChanged(state.query, filter) },
        onPlay = { torrent, file -> stateHolder.onTorrentAction(TorrentsIntent.PlayFile(torrent, file)) },
        onToggle = { hash -> stateHolder.onTorrentAction(TorrentsIntent.ToggleExpanded(hash)) },
        onRemove = { torrent -> stateHolder.onTorrentAction(TorrentsIntent.RemoveRequested(torrent)) },
        onDrop = { hash -> stateHolder.onTorrentAction(TorrentsIntent.Drop(hash)) },
        onRemoveConfirmed = { stateHolder.onTorrentAction(TorrentsIntent.RemoveConfirmed) },
        onRemoveDismissed = { stateHolder.onTorrentAction(TorrentsIntent.RemoveDismissed) },
        onMagnetDismissed = { stateHolder.onMagnetVisibilityChanged(false) },
        onMagnetLinkChanged = { link -> stateHolder.onMagnetChanged(link, state.magnetTitle) },
        onMagnetTitleChanged = { title -> stateHolder.onMagnetChanged(state.magnetLink, title) },
        onMagnetSubmitted = stateHolder::onMagnetSubmitted,
        onNoticeDismissed = stateHolder::onNoticeDismissed,
    )
    LaunchedEffect(Unit) { stateHolder.onScreenEntered() }
    DisposableEffect(Unit) {
        onDispose { stateHolder.onScreenExited() }
    }
    TorrentsContent(state, actions)
}

@Composable
private fun TorrentsContent(state: TorrentsUiState, actions: TorrentsActions) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TorrentsHeader(
            state = state.serverState,
            onRefresh = actions.onRefresh,
            onAddMagnet = actions.onAddMagnet,
        )
        if (state.loading) {
            TorrentStatsSkeleton()
        } else {
            TorrentStats(state.stats)
        }
        TorrentSearchField(state.query, actions.onQueryChanged)
        TorrentFilterChips(state.filterCounts, state.filter, actions.onFilterSelected)
        state.error?.let { Text(localizedText(it), color = MaterialTheme.colorScheme.error) }
        if (state.loading) {
            TorrentSkeletonList()
        } else {
            if (state.torrents.isEmpty() && state.error == null) {
                Text(localizedText("noTorrents"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TorrentList(
                model = TorrentListModel(state.visibleTorrents, state.expanded, state.linked, state.progressByHash),
                handlers = TorrentListHandlers(
                    onPlay = actions.onPlay,
                    onToggle = actions.onToggle,
                    onRemove = actions.onRemove,
                    onDrop = actions.onDrop,
                ),
            )
        }
    }
    TorrentsDialogs(state, actions)
}

@Composable
private fun TorrentsDialogs(state: TorrentsUiState, actions: TorrentsActions) {
    state.pendingRemoval?.let { torrent ->
        RemoveTorrentDialog(
            torrent = torrent,
            onConfirm = actions.onRemoveConfirmed,
            onDismiss = actions.onRemoveDismissed,
        )
    }
    if (state.magnetOpen) {
        MagnetDialog(state, actions)
    }
    state.notice?.let { key ->
        NoticeDialog(key, actions.onNoticeDismissed)
    }
}

@Composable
private fun TorrentStats(stats: TorrentsStats) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.height(IntrinsicSize.Max),
    ) {
        StatTile(
            label = localizedText("download"),
            value = formatSpeed(stats.downloadSpeed),
            style = StatTileStyle(icon = Icons.Default.ArrowDownward, tint = SuccessColor),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        StatTile(
            label = localizedText("upload"),
            value = formatSpeed(stats.uploadSpeed),
            style = StatTileStyle(icon = Icons.Default.ArrowUpward, tint = MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        StatTile(
            label = localizedText("activeTorrents"),
            value = "${stats.activeCount} / ${stats.totalCount}",
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        StatTile(
            label = localizedText("cacheOnDisk"),
            value = formatSize(stats.cacheBytes),
            hint = "${localizedText("limit")} ${formatSize(stats.cacheLimitBytes)} × ${stats.cachingCount}",
            style = StatTileStyle(isWarning = stats.overBudget),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
    // TorrServer never checks free disk space and its cache limit is per
    // torrent, so the UI says that out loud instead of hiding it.
    Text(
        text = "${localizedText("cacheBudget")}: ${formatSize(stats.worstCaseBytes)} · " +
            "${localizedText("free")} ${formatSize(stats.freeBytes)}",
        style = MaterialTheme.typography.bodySmall,
        color = if (stats.overBudget) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}

@Composable
private fun TorrentSearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = { Text(localizedText("torrentSearchPlaceholder")) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = localizedText("clear"))
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ColumnScope.TorrentList(model: TorrentListModel, handlers: TorrentListHandlers) {
    val listState = rememberLazyListState()
    Box(Modifier.fillMaxWidth().weight(1f)) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(model.torrents, key = { it.hash.ifBlank { "${it.title}|${it.timestamp}" } }) { torrent ->
                val link = model.linked[torrent.hash]
                TorrentCard(
                    torrent = torrent,
                    state = TorrentCardUiState(
                        expanded = torrent.hash in model.expanded,
                        tracker = link?.tracker,
                        quality = link?.quality,
                        addedAgo = addedAgo(torrent),
                        progressByPath = model.progressByHash[torrent.hash.lowercase()].orEmpty(),
                    ),
                    actions = TorrentCardActions(
                        onToggle = { handlers.onToggle(torrent.hash) },
                        onRemove = { handlers.onRemove(torrent) },
                        onDrop = { handlers.onDrop(torrent.hash) },
                        onPlay = { file -> handlers.onPlay(torrent, file) },
                    ),
                )
            }
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(listState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )
    }
}

@Composable
private fun RemoveTorrentDialog(torrent: TorrentItem, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localizedText("torrentRemoveTitle")) },
        text = { Text(localizedText("torrentRemoveText", "title" to torrent.displayTitle)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(localizedText("remove")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(localizedText("cancel")) }
        },
    )
}

@Composable
private fun NoticeDialog(notice: MessageKey, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localizedText("torrents")) },
        text = { Text(localizedText(notice)) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(localizedText("close")) }
        },
    )
}

/** "added 2 h ago" caption, or `null` when the server reports no timestamp. */
@Composable
private fun addedAgo(torrent: TorrentItem): String? {
    if (torrent.timestamp <= 0) return null
    val seconds = System.currentTimeMillis() / 1000 - torrent.timestamp
    return when {
        seconds < SECONDS_PER_MINUTE -> localizedText("addedJustNow")

        seconds < SECONDS_PER_HOUR ->
            localizedText("addedMinutes", "n" to (seconds / SECONDS_PER_MINUTE).toString())

        seconds < SECONDS_PER_DAY ->
            localizedText("addedHours", "n" to (seconds / SECONDS_PER_HOUR).toString())

        else -> localizedText("addedDays", "n" to (seconds / SECONDS_PER_DAY).toString())
    }
}

@Composable
private fun TorrentsHeader(state: TorrentsServerState, onRefresh: () -> Unit, onAddMagnet: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(localizedText("torrents"), style = MaterialTheme.typography.headlineMedium)
            TorrServerStatusRow(state)
        }
        IconButton(onClick = onRefresh) {
            Icon(Icons.Default.Refresh, contentDescription = localizedText("refresh"))
        }
        Spacer(Modifier.width(4.dp))
        Button(onClick = onAddMagnet) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(localizedText("magnet"))
        }
    }
}
