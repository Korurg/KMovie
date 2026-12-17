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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.playback.ResumePoints
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.TorrentsController
import com.github.korurg.feature.torrserver.api.response.TorrentStatus
import com.github.korurg.feature.torrserver.domain.StorageInfo
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.ui.MessageKey
import com.github.korurg.ui.formatSize
import com.github.korurg.ui.formatSpeed
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.SuccessColor
import org.koin.compose.koinInject

private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3_600
private const val SECONDS_PER_DAY = 86_400

/** Live torrents of TorrServer: counters, filters, list and forced removal. */
@Composable
fun TorrentsPage(
    controller: TorrentsController = koinInject(),
    service: TorrServerService = koinInject(),
    addService: LibraryAddService = koinInject(),
    playService: PlaybackService = koinInject(),
    resumePoints: ResumePoints = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val state = remember(controller, addService, playService, resumePoints, scope) {
        TorrentsPageState(controller, addService, playService, resumePoints, scope)
    }
    val torrents by controller.torrents.collectAsState()
    val storage by controller.storage.collectAsState()
    val error by controller.error.collectAsState()
    val serverState by service.state.collectAsState()
    val linked by controller.linked.collectAsState()

    TorrentsPageEffects(controller, playService, state, torrents)

    val visible = remember(torrents, state.filter, state.query) {
        torrents
            .filter { state.filter.matches(it) }
            .filter { torrent ->
                state.query.isBlank() ||
                    torrent.displayTitle.contains(state.query, true) ||
                    torrent.hash.contains(state.query, true)
            }
    }

    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TorrentsHeader(
            state = serverState,
            onRefresh = state::refresh,
            onAddMagnet = { state.magnetOpen = true },
        )
        TorrentStats(torrents, storage, service)
        TorrentSearchField(state.query) { state.query = it }
        TorrentFilterChips(torrents, state.filter) { state.filter = it }
        error?.let { Text(localizedText(it), color = MaterialTheme.colorScheme.error) }
        if (torrents.isEmpty() && error == null) {
            Text(localizedText("noTorrents"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TorrentList(
            model = TorrentListModel(visible, state.expanded, linked, state.progressByHash),
            handlers = TorrentListHandlers(
                onPlay = state::playFile,
                onToggle = state::toggle,
                onRemove = { state.pendingRemoval = it },
                onDrop = state::drop,
            ),
        )
    }

    TorrentsDialogs(state)
}

@Composable
private fun TorrentsPageEffects(
    controller: TorrentsController,
    playService: PlaybackService,
    state: TorrentsPageState,
    torrents: List<TorrentStatus>,
) {
    DisposableEffect(Unit) {
        controller.start()
        onDispose { controller.stop() }
    }
    // Resume positions for the visible torrents, refreshed when the set of torrents
    // changes and when a session ends (the position just watched is the freshest).
    val activePlayback by playService.active.collectAsState()
    val trackedHashes = remember(torrents) {
        torrents.map { it.hash.lowercase() }.filter { it.isNotBlank() }.distinct()
    }
    LaunchedEffect(trackedHashes, activePlayback) {
        state.loadProgress(trackedHashes)
    }

    val playbackNotice by playService.notices.collectAsState()
    LaunchedEffect(playbackNotice) {
        playbackNotice?.let {
            state.notice = it
            playService.consumeNotice()
        }
    }
}

@Composable
private fun TorrentsDialogs(state: TorrentsPageState) {
    state.pendingRemoval?.let { torrent ->
        RemoveTorrentDialog(
            torrent = torrent,
            onConfirm = state::removePending,
            onDismiss = { state.pendingRemoval = null },
        )
    }
    if (state.magnetOpen) {
        MagnetDialog(
            onDismiss = { state.magnetOpen = false },
            onAdd = state::addMagnet,
        )
    }
    state.notice?.let { key ->
        NoticeDialog(key) { state.notice = null }
    }
}

@Composable
private fun TorrentStats(torrents: List<TorrentStatus>, storage: StorageInfo, service: TorrServerService) {
    val caching = torrents.count { it.state.inMemory }
    val cacheLimit = service.config.cachePerTorrentBytes
    val worstCase = cacheLimit * caching.coerceAtLeast(1)
    val overBudget = storage.freeBytes > 0 && worstCase > storage.freeBytes
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.height(IntrinsicSize.Max),
    ) {
        StatTile(
            label = localizedText("download"),
            value = formatSpeed(torrents.sumOf { it.downloadSpeed }),
            style = StatTileStyle(icon = Icons.Default.ArrowDownward, tint = SuccessColor),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        StatTile(
            label = localizedText("upload"),
            value = formatSpeed(torrents.sumOf { it.uploadSpeed }),
            style = StatTileStyle(icon = Icons.Default.ArrowUpward, tint = MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        StatTile(
            label = localizedText("activeTorrents"),
            value = "${torrents.count { it.state.inMemory }} / ${torrents.size}",
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
        StatTile(
            label = localizedText("cacheOnDisk"),
            value = formatSize(storage.cacheBytes),
            hint = "${localizedText("limit")} ${formatSize(cacheLimit)} × $caching",
            style = StatTileStyle(isWarning = overBudget),
            modifier = Modifier.weight(1f).fillMaxHeight(),
        )
    }
    // TorrServer never checks free disk space and its cache limit is per
    // torrent, so the UI says that out loud instead of hiding it.
    Text(
        text = "${localizedText("cacheBudget")}: ${formatSize(worstCase)} · " +
            "${localizedText("free")} ${formatSize(storage.freeBytes)}",
        style = MaterialTheme.typography.bodySmall,
        color = if (overBudget) {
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
                        tracker = link?.release?.tracker,
                        quality = link?.release?.quality?.label,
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
private fun RemoveTorrentDialog(torrent: TorrentStatus, onConfirm: () -> Unit, onDismiss: () -> Unit) {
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
private fun addedAgo(torrent: TorrentStatus): String? {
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
private fun TorrentsHeader(state: TorrServerState, onRefresh: () -> Unit, onAddMagnet: () -> Unit) {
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
