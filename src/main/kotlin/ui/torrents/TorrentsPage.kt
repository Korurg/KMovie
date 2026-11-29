package com.github.korurg.ui.torrents

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.entity.WatchProgress
import com.github.korurg.torrserver.TorrentAddService
import com.github.korurg.torrserver.TorrentsController
import com.github.korurg.torrserver.TorrServerService
import com.github.korurg.torrserver.domain.AddTorrentResult
import com.github.korurg.torrserver.api.response.TorrentStatus
import com.github.korurg.torrserver.domain.TorrServerState
import com.github.korurg.vlc.domain.PlaybackRequest
import com.github.korurg.vlc.PlaybackService
import com.github.korurg.ui.formatSize
import com.github.korurg.ui.formatSpeed
import com.github.korurg.ui.localizedText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/** Live torrents of TorrServer: counters, filters, list and forced removal. */
@Composable
fun TorrentsPage(
    controller: TorrentsController = koinInject(),
    service: TorrServerService = koinInject(),
    addService: TorrentAddService = koinInject(),
    playService: PlaybackService = koinInject(),
    watchProgress: WatchProgressRepository = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val torrents by controller.torrents.collectAsState()
    val storage by controller.storage.collectAsState()
    val error by controller.error.collectAsState()
    val state by service.state.collectAsState()
    val adding by addService.inProgress.collectAsState()

    var filter by remember { mutableStateOf(TorrentFilter.ALL) }
    var query by remember { mutableStateOf("") }
    // A set, not a single hash: several cards can stay open at once, and each one
    // closes only when its own card is clicked again.
    var expanded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingRemoval by remember { mutableStateOf<TorrentStatus?>(null) }
    var magnetOpen by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        controller.start()
        onDispose { controller.stop() }
    }

    val visible = remember(torrents, filter, query) {
        torrents
            .filter { filter.matches(it) }
            .filter { torrent ->
                query.isBlank() || torrent.displayTitle.contains(query, true) ||
                    torrent.hash.contains(query, true)
            }
    }
    val caching = torrents.count { it.state.inMemory }
    val cacheLimit = service.config.cachePerTorrentBytes
    val worstCase = cacheLimit * caching.coerceAtLeast(1)
    val overBudget = storage.freeBytes > 0 && worstCase > storage.freeBytes
    val linked by controller.linked.collectAsState()

    // Resume positions for the visible torrents, refreshed when the set of torrents
    // changes and when a session ends (the position just watched is the freshest).
    val activePlayback by playService.active.collectAsState()
    var progressByHash by remember { mutableStateOf<Map<String, List<WatchProgress>>>(emptyMap()) }
    val trackedHashes = remember(torrents) {
        torrents.map { it.hash.lowercase() }.filter { it.isNotBlank() }.distinct()
    }
    LaunchedEffect(trackedHashes, activePlayback) {
        progressByHash = withContext(Dispatchers.IO) {
            runCatching { watchProgress.byHashes(trackedHashes) }.getOrDefault(emptyMap())
        }
    }

    val playbackNotice by playService.notices.collectAsState()
    LaunchedEffect(playbackNotice) {
        playbackNotice?.let {
            notice = it
            playService.consumeNotice()
        }
    }

    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TorrentsHeader(
            state = state,
            onRefresh = { scope.launch { controller.refresh(); controller.updateStorage() } },
            onAddMagnet = { magnetOpen = true },
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.height(IntrinsicSize.Max)
        ) {
            StatTile(
                label = localizedText("download"),
                value = formatSpeed(torrents.sumOf { it.downloadSpeed }),
                icon = Icons.Default.ArrowDownward,
                tint = Color(0xFF81C784),
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            StatTile(
                label = localizedText("upload"),
                value = formatSpeed(torrents.sumOf { it.uploadSpeed }),
                icon = Icons.Default.ArrowUpward,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            StatTile(
                label = localizedText("activeTorrents"),
                value = "${torrents.count { it.state.inMemory }} / ${torrents.size}",
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            StatTile(
                label = localizedText("cacheOnDisk"),
                value = formatSize(storage.cacheBytes),
                hint = "${localizedText("limit")} ${formatSize(cacheLimit)} × $caching",
                isWarning = overBudget,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }

        // TorrServer never checks free disk space and its cache limit is per
        // torrent, so the UI says that out loud instead of hiding it.
        Text(
            text = "${localizedText("cacheBudget")}: ${formatSize(worstCase)} · " +
                "${localizedText("free")} ${formatSize(storage.freeBytes)}",
            style = MaterialTheme.typography.bodySmall,
            color = if (overBudget) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text(localizedText("torrentSearchPlaceholder")) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = localizedText("clear"))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        TorrentFilterChips(torrents, filter) { filter = it }

        error?.let { Text(localizedText(it), color = MaterialTheme.colorScheme.error) }
        if (torrents.isEmpty() && error == null) {
            Text(localizedText("noTorrents"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        val listState = rememberLazyListState()
        Box(Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(visible, key = { it.hash.ifBlank { "${it.title}|${it.timestamp}" } }) { torrent ->
                    val link = linked[torrent.hash]
                    TorrentCard(
                        torrent = torrent,
                        expanded = torrent.hash in expanded,
                        tracker = link?.release?.tracker,
                        quality = link?.release?.quality?.let { qualityLabel(it) },
                        addedAgo = addedAgo(torrent),
                        progressByPath = progressByHash[torrent.hash.lowercase()]
                            ?.associate { it.filePath to it.positionSeconds }
                            .orEmpty(),
                        onPlay = { file ->
                            playService.play(
                                PlaybackRequest(
                                    torrentHash = torrent.hash,
                                    filePath = file.path,
                                    fileIndex = file.id,
                                    fallbackFile = file,
                                )
                            )
                        },
                        onToggle = {
                            expanded = if (torrent.hash in expanded) {
                                expanded - torrent.hash
                            } else {
                                expanded + torrent.hash
                            }
                        },
                        onRemove = { pendingRemoval = torrent },
                        onDrop = { scope.launch { controller.drop(torrent.hash) } }
                    )
                }
            }
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(listState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
            )
        }
    }

    pendingRemoval?.let { torrent ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text(localizedText("torrentRemoveTitle")) },
            text = { Text(localizedText("torrentRemoveText").replace("{title}", torrent.displayTitle)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRemoval = null
                    scope.launch { controller.remove(torrent.hash) }
                }) { Text(localizedText("remove")) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) { Text(localizedText("cancel")) }
            }
        )
    }

    if (magnetOpen) {
        MagnetDialog(
            onDismiss = { magnetOpen = false },
            onAdd = { link, title ->
                magnetOpen = false
                scope.launch {
                    when (val result = addService.addManual(link, title)) {
                        is AddTorrentResult.Ready -> {
                            notice = "torrentAdded"
                            playService.play(
                                PlaybackRequest(
                                    torrentHash = result.status.hash,
                                    filePath = result.video.path,
                                    fileIndex = result.video.id,
                                    fallbackFile = result.video,
                                )
                            )
                        }

                        is AddTorrentResult.NoVideo -> notice = "torrentAddedNoVideo"
                        is AddTorrentResult.Failed -> notice = result.messageKey
                    }
                    controller.refresh()
                    controller.updateStorage()
                }
            }
        )
    }

    notice?.let { key ->
        AlertDialog(
            onDismissRequest = { notice = null },
            title = { Text(localizedText("torrents")) },
            text = { Text(localizedText(key)) },
            confirmButton = {
                TextButton(onClick = { notice = null }) { Text(localizedText("close")) }
            }
        )
    }
}

@Composable
private fun qualityLabel(quality: String): String = when (quality) {
    "P720" -> "720p"
    "P1080" -> "1080p"
    "P2160" -> "2160p"
    else -> quality
}

/** "added 2 h ago" caption, or `null` when the server reports no timestamp. */
@Composable
private fun addedAgo(torrent: TorrentStatus): String? {
    if (torrent.timestamp <= 0) return null
    val seconds = System.currentTimeMillis() / 1000 - torrent.timestamp
    return when {
        seconds < 60 -> localizedText("addedJustNow")
        seconds < 3600 -> localizedText("addedMinutes").replace("{n}", (seconds / 60).toString())
        seconds < 86_400 -> localizedText("addedHours").replace("{n}", (seconds / 3600).toString())
        else -> localizedText("addedDays").replace("{n}", (seconds / 86_400).toString())
    }
}

@Composable
private fun TorrentsHeader(
    state: TorrServerState,
    onRefresh: () -> Unit,
    onAddMagnet: () -> Unit,
) {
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
