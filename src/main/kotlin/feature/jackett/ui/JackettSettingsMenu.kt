package com.github.korurg.feature.jackett.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.FlareSolverrConfig
import com.github.korurg.configuration.model.FlareSolverrMode
import com.github.korurg.configuration.model.IndexerPriorityConfig
import com.github.korurg.configuration.model.JackettConnection
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.JackettDockerService
import com.github.korurg.feature.jackett.JackettProxyRules
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import com.github.korurg.feature.jackett.domain.JackettIndexerInfo
import com.github.korurg.feature.settings.ui.Choice
import com.github.korurg.feature.settings.ui.SettingPicker
import com.github.korurg.feature.settings.ui.SettingsDivider
import com.github.korurg.feature.settings.ui.SettingsPage
import com.github.korurg.feature.settings.ui.SettingsSection
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.theme.SuccessColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun JackettSettingsMenu(
    configurationService: ConfigurationService = koinInject(),
    dockerService: JackettDockerService = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val config = configurationService.appConfig
    var connections by remember { mutableStateOf(config.jackettConfig.normalized().ordered) }
    val proxyServers = config.proxyConfig.usableServers
    var addMenuOpen by remember { mutableStateOf(false) }
    val states by dockerService.states.collectAsState()
    var indexersByConnection by remember { mutableStateOf<Map<String, List<JackettIndexerInfo>>>(emptyMap()) }
    var loadingIndexers by remember { mutableStateOf<Set<String>>(emptySet()) }
    var indexerErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val connectionBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggedConnectionId by remember { mutableStateOf<String?>(null) }
    var connectionDragCooldownUntil by remember { mutableStateOf(0L) }

    fun persist(next: List<JackettConnection>) {
        connections = next
        val current = configurationService.appConfig
        configurationService.save(
            appConfig = current.copy(
                jackettConfig = JackettConnections.update(current.jackettConfig.normalized(), next),
            ),
        )
    }

    fun loadIndexers(connectionId: String) {
        if (connectionId in loadingIndexers) return
        loadingIndexers = loadingIndexers + connectionId
        indexerErrors = indexerErrors - connectionId
        scope.launch {
            try {
                val latest = connections.firstOrNull { it.id == connectionId } ?: return@launch
                val list = dockerService.loadIndexers(latest)
                indexersByConnection = indexersByConnection + (connectionId to list)
                val current = connections.firstOrNull { it.id == connectionId }
                if (current != null) {
                    val merged = JackettConnections.mergeIndexerOrder(current.indexerPriority.order, list.map { it.id })
                    if (merged != current.indexerPriority.order) {
                        val updated =
                            JackettConnections.withIndexerPriority(
                                current,
                                current.indexerPriority.copy(order = merged),
                            )
                        persist(connections.map { if (it.id == updated.id) updated else it })
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                indexerErrors = indexerErrors + (connectionId to (e.message ?: ""))
            } finally {
                loadingIndexers = loadingIndexers - connectionId
            }
        }
    }

    fun replace(connection: JackettConnection) {
        val previous = connections.firstOrNull { it.id == connection.id }
        persist(connections.map { if (it.id == connection.id) connection else it })
        if (JackettConnections.requiresRestart(previous, connection)) {
            dockerService.scheduleRestart(connection.id)
        }
        if (!connection.indexerPriority.enabled && previous?.indexerPriority?.enabled == true) return
        val canAutoLoad =
            connection !is DockerJackettConnection || states[connection.id] is JackettConnectionState.Running
        if (connection.indexerPriority.enabled &&
            connection.indexerPriority.order.isEmpty() &&
            connection.id !in indexerErrors &&
            canAutoLoad
        ) {
            loadIndexers(connection.id)
        }
    }

    fun dragConnectionTo(rootY: Float) {
        val id = draggedConnectionId ?: return
        if (System.currentTimeMillis() < connectionDragCooldownUntil) return
        val targetIndex = connections.indexOfFirst { item ->
            val bounds = connectionBounds[item.id] ?: return@indexOfFirst false
            rootY >= bounds.top && rootY <= bounds.bottom
        }
        if (targetIndex < 0) return
        val currentIndex = connections.indexOfFirst { it.id == id }
        if (currentIndex < 0 || currentIndex == targetIndex) return
        persist(JackettConnections.moveTo(connections, id, targetIndex))
        connectionDragCooldownUntil = System.currentTimeMillis() + 180
    }

    LaunchedEffect(connections, states) {
        connections.filter { it.indexerPriority.enabled }.forEach { connection ->
            val canAutoLoad =
                connection !is DockerJackettConnection || states[connection.id] is JackettConnectionState.Running
            if (canAutoLoad &&
                indexersByConnection[connection.id] == null &&
                connection.id !in loadingIndexers &&
                connection.id !in indexerErrors
            ) {
                loadIndexers(connection.id)
            }
        }
    }

    SettingsPage(
        title = localizedText("jackettSettings"),
        description = localizedText("jackettSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("jackettConnections")) {
            Text(
                text = localizedText("jackettPriorityHint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            connections.forEachIndexed { index, connection ->
                if (index > 0) SettingsDivider()
                ConnectionEditor(
                    index = index,
                    connection = connection,
                    state = states[connection.id] ?: JackettConnectionState.Idle,
                    proxyServers = proxyServers,
                    indexers = indexersByConnection[connection.id].orEmpty(),
                    indexersLoading = connection.id in loadingIndexers,
                    indexerError = indexerErrors[connection.id],
                    dragging = draggedConnectionId == connection.id,
                    canMoveUp = index > 0,
                    canMoveDown = index < connections.lastIndex,
                    onChange = ::replace,
                    onLoadIndexers = { loadIndexers(connection.id) },
                    onBoundsChange = { bounds -> connectionBounds[connection.id] = bounds },
                    onDragStart = { draggedConnectionId = connection.id },
                    onDragTo = ::dragConnectionTo,
                    onDragEnd = { draggedConnectionId = null },
                    onMoveUp = { persist(JackettConnections.moveUp(connections, connection.id)) },
                    onMoveDown = { persist(JackettConnections.moveDown(connections, connection.id)) },
                    onRemove = {
                        dockerService.stopConnectionInBackground(connection.id)
                        persist(JackettConnections.remove(connections, connection.id))
                    },
                    onCheck = {
                        scope.launch { dockerService.check(connection) }
                    },
                    onOpen = { openInBrowser(JackettConnections.webUrl(connection)) },
                )
            }
            Row(Modifier.padding(top = 12.dp)) {
                Box {
                    OutlinedButton(onClick = { addMenuOpen = true }) {
                        Text(localizedText("jackettAddConnection"))
                    }
                    DropdownMenu(expanded = addMenuOpen, onDismissRequest = { addMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(localizedText("jackettAddRemote")) },
                            onClick = {
                                addMenuOpen = false
                                persist(JackettConnections.addRemote(connections))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(localizedText("jackettAddDocker")) },
                            onClick = {
                                addMenuOpen = false
                                persist(JackettConnections.addDocker(connections))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionEditor(
    index: Int,
    connection: JackettConnection,
    state: JackettConnectionState,
    proxyServers: List<ProxyServer>,
    indexers: List<JackettIndexerInfo>,
    indexersLoading: Boolean,
    indexerError: String?,
    dragging: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onChange: (JackettConnection) -> Unit,
    onLoadIndexers: () -> Unit,
    onBoundsChange: (Rect) -> Unit,
    onDragStart: () -> Unit,
    onDragTo: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onCheck: () -> Unit,
    onOpen: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    var indexersExpanded by remember(connection.id) { mutableStateOf(true) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(
                if (dragging) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                shape,
            )
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .onGloballyPositioned { onBoundsChange(it.boundsInRoot()) }
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            DragHandle(
                onDragStart = onDragStart,
                onDragTo = onDragTo,
                onDragEnd = onDragEnd,
            )
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${index + 1}. ${connection.name.ifBlank { localizedText("jackettConnection") }}",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = localizedText(
                            if (connection is DockerJackettConnection) "jackettDocker" else "jackettRemote",
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                StatusRow(state, Modifier.fillMaxWidth().padding(top = 4.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(28.dp)) {
                    Text("↑", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(28.dp)) {
                    Text("↓", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onRemove) {
                    Text(localizedText("jackettRemove"))
                }
            }
        }
        when (connection) {
            is RemoteJackettInstance -> SettingBlock(localizedText("jackettSectionRemote")) {
                RemoteFields(connection, onChange)
            }

            is DockerJackettConnection -> {
                SettingBlock(localizedText("jackettSectionDocker")) {
                    DockerFields(connection, onChange)
                }
                SettingBlock(localizedText("flaresolverrTitle")) {
                    FlareSolverrFields(connection.flareSolverr) { fs -> onChange(connection.copy(flareSolverr = fs)) }
                }
                SettingBlock(localizedText("jackettSectionProxy")) {
                    ProxyFields(connection, proxyServers, onChange)
                }
            }
        }
        SettingBlock(
            title = localizedText("jackettSectionIndexers"),
            expanded = indexersExpanded,
            onToggle = { indexersExpanded = !indexersExpanded },
        ) {
            IndexerPriorityFields(
                connection = connection,
                indexers = indexers,
                loading = indexersLoading,
                error = indexerError,
                onChange = { priority -> onChange(JackettConnections.withIndexerPriority(connection, priority)) },
                onLoad = onLoadIndexers,
            )
        }
        Row(
            modifier = Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = onCheck) { Text(localizedText("jackettCheck")) }
            OutlinedButton(onClick = onOpen) { Text(localizedText("jackettOpenInBrowser")) }
        }
    }
}

@Composable
private fun SettingBlock(
    title: String,
    expanded: Boolean = true,
    onToggle: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(CardColor, shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            if (onToggle != null) {
                IconButton(onClick = onToggle, modifier = Modifier.size(28.dp)) {
                    Text(
                        text = if (expanded) "▾" else "▸",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (expanded) {
            Column(Modifier.padding(top = 6.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun DragHandle(onDragStart: () -> Unit, onDragTo: (Float) -> Unit, onDragEnd: () -> Unit) {
    val currentStart by rememberUpdatedState(onDragStart)
    val currentMove by rememberUpdatedState(onDragTo)
    val currentEnd by rememberUpdatedState(onDragEnd)
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier = Modifier
            .onGloballyPositioned { coordinates = it }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { currentStart() },
                    onDragEnd = { currentEnd() },
                    onDragCancel = { currentEnd() },
                    onDrag = { change, _ ->
                        change.consume()
                        val rootY = coordinates?.localToRoot(change.position)?.y ?: return@detectDragGestures
                        currentMove(rootY)
                    },
                )
            }
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Text("⋮⋮", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RemoteFields(connection: RemoteJackettInstance, onChange: (RemoteJackettInstance) -> Unit) {
    OutlinedTextField(
        value = connection.name,
        onValueChange = { onChange(connection.copy(name = it)) },
        label = { Text(localizedText("jackettName")) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
    OutlinedTextField(
        value = connection.url,
        onValueChange = { onChange(connection.copy(url = it.trim())) },
        label = { Text(localizedText("jackettUrl")) },
        placeholder = { Text("http://localhost:9117") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
    OutlinedTextField(
        value = connection.apiKey,
        onValueChange = { onChange(connection.copy(apiKey = it.trim())) },
        label = { Text(localizedText("jackettApiKey")) },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
}

@Composable
private fun DockerFields(connection: DockerJackettConnection, onChange: (DockerJackettConnection) -> Unit) {
    OutlinedTextField(
        value = connection.name,
        onValueChange = { onChange(connection.copy(name = it)) },
        label = { Text(localizedText("jackettName")) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = connection.image,
        onValueChange = { onChange(connection.copy(image = it.trim())) },
        label = { Text(localizedText("jackettImage")) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = connection.port.toString(),
            onValueChange = { text ->
                text.filter(Char::isDigit).take(5).toIntOrNull()?.takeIf { it in 1..65535 }?.let { port ->
                    onChange(connection.copy(port = port))
                }
            },
            label = { Text(localizedText("jackettPort")) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = connection.configPath,
            onValueChange = { onChange(connection.copy(configPath = it.trim())) },
            label = { Text(localizedText("jackettConfigPath")) },
            singleLine = true,
            modifier = Modifier.weight(2f),
        )
    }
}

@Composable
private fun ProxyFields(
    connection: DockerJackettConnection,
    proxyServers: List<ProxyServer>,
    onChange: (DockerJackettConnection) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(localizedText("jackettUseProxy"), style = MaterialTheme.typography.bodyLarge)
            Text(
                localizedText("jackettUseProxyDescription"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = connection.useProxy,
            onCheckedChange = { enabled ->
                val selected = connection.proxyServerId?.takeIf { id -> proxyServers.any { it.id == id } }
                    ?: proxyServers.firstOrNull()?.id
                onChange(connection.copy(useProxy = enabled, proxyServerId = selected))
            },
        )
    }
    if (!connection.useProxy) return
    if (proxyServers.isEmpty()) {
        Text(
            text = localizedText("jackettNoProxyConfigured"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        return
    }
    val configuredIds = proxyServers.map { it.id }.toSet()
    val missingId = connection.proxyServerId?.takeIf { it !in configuredIds }
    val selectedId = connection.proxyServerId ?: proxyServers.first().id
    val options = proxyServers.map { Choice(it.id, it.displayName) } +
        listOfNotNull(missingId?.let { Choice(it, localizedText("jackettProxyUnavailable")) })
    Column(Modifier.padding(top = 8.dp)) {
        Text(
            text = localizedText("jackettProxyServer"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SettingPicker(
            options = options,
            selected = selectedId,
            onSelect = { onChange(connection.copy(proxyServerId = it)) },
            modifier = Modifier.padding(top = 4.dp),
        )
        val selectedProxy = proxyServers.firstOrNull { it.id == selectedId }
        if (selectedProxy != null && JackettProxyRules.isLoopback(selectedProxy.host) &&
            !JackettProxyRules.supportsHostNetwork()
        ) {
            Text(
                text = localizedText("jackettLocalProxyHint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun FlareSolverrFields(fs: FlareSolverrConfig, onChange: (FlareSolverrConfig) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                localizedText("flaresolverrDescription"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = fs.enabled, onCheckedChange = { onChange(fs.copy(enabled = it)) })
    }
    if (!fs.enabled) return
    Row(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = { onChange(fs.copy(mode = FlareSolverrMode.DOCKER)) },
            enabled = fs.mode != FlareSolverrMode.DOCKER,
        ) {
            Text(localizedText("flaresolverrModeDocker"))
        }
        OutlinedButton(
            onClick = { onChange(fs.copy(mode = FlareSolverrMode.REMOTE)) },
            enabled = fs.mode != FlareSolverrMode.REMOTE,
        ) {
            Text(localizedText("flaresolverrModeRemote"))
        }
    }
    if (fs.mode == FlareSolverrMode.DOCKER) {
        OutlinedTextField(
            value = fs.image,
            onValueChange = { onChange(fs.copy(image = it.trim())) },
            label = { Text(localizedText("jackettImage")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = fs.port.toString(),
                onValueChange = { text ->
                    text.filter(Char::isDigit).take(5).toIntOrNull()?.takeIf { it in 1..65535 }?.let { port ->
                        onChange(fs.copy(port = port))
                    }
                },
                label = { Text(localizedText("jackettPort")) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = fs.tmpfsMb.toString(),
                onValueChange = { text ->
                    text.filter(Char::isDigit).take(5).toIntOrNull()?.takeIf { it in 16..8192 }?.let { mb ->
                        onChange(fs.copy(tmpfsMb = mb))
                    }
                },
                label = { Text(localizedText("flaresolverrTmpfs")) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
    } else {
        OutlinedTextField(
            value = fs.url,
            onValueChange = { onChange(fs.copy(url = it.trim())) },
            label = { Text(localizedText("flaresolverrUrl")) },
            placeholder = { Text(FlareSolverrConfig.CONFIG_URL) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}

@Composable
private fun IndexerPriorityFields(
    connection: JackettConnection,
    indexers: List<JackettIndexerInfo>,
    loading: Boolean,
    error: String?,
    onChange: (IndexerPriorityConfig) -> Unit,
    onLoad: () -> Unit,
) {
    val priority = connection.indexerPriority
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(localizedText("jackettIndexerPriority"), style = MaterialTheme.typography.bodyLarge)
            Text(
                localizedText("jackettIndexerPriorityDescription"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = priority.enabled, onCheckedChange = { onChange(priority.copy(enabled = it)) })
    }
    if (!priority.enabled) return
    Text(
        text = localizedText("jackettIndexerPriorityHint"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 8.dp),
    ) {
        Text(
            text = localizedText("jackettIndexerBatchSize"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = priority.batchSize.toString(),
            onValueChange = { text ->
                text.filter(Char::isDigit).take(2).toIntOrNull()
                    ?.takeIf { it in IndexerPriorityConfig.MIN_BATCH_SIZE..IndexerPriorityConfig.MAX_BATCH_SIZE }
                    ?.let { onChange(priority.copy(batchSize = it)) }
            },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(onClick = onLoad, enabled = !loading) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            } else {
                Text(localizedText(if (indexers.isEmpty()) "jackettLoadIndexers" else "jackettLoadIndexersAgain"))
            }
        }
    }
    error?.takeIf { it.isNotBlank() }?.let { message ->
        Text(
            text = localizedText("jackettLoadIndexersError", "error" to message),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
    if (indexers.isEmpty() && priority.order.isEmpty()) {
        Text(
            text = localizedText("jackettIndexersEmpty"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        return
    }
    var search by remember(connection.id) { mutableStateOf("") }
    OutlinedTextField(
        value = search,
        onValueChange = { search = it },
        placeholder = { Text(localizedText("jackettIndexerSearch")) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
    val byId = indexers.associateBy { it.id }
    val query = search.trim()
    val visibleIds = priority.order.filter { id ->
        query.isEmpty() ||
            id.contains(query, ignoreCase = true) ||
            byId[id]?.title?.contains(query, ignoreCase = true) == true
    }
    if (visibleIds.isEmpty()) {
        Text(
            text = localizedText("jackettIndexersNoMatch"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        return
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(6.dp)),
    ) {
        visibleIds.forEach { id ->
            val position = priority.order.indexOf(id)
            val info = byId[id]
            key(id) {
                IndexerRow(
                    id = id,
                    title = info?.title?.takeIf { it.isNotBlank() } ?: id,
                    type = info?.type.orEmpty(),
                    position = position,
                    total = priority.order.size,
                    priority = priority,
                    onChange = onChange,
                )
            }
        }
    }
}

@Composable
private fun IndexerRow(
    id: String,
    title: String,
    type: String,
    position: Int,
    total: Int,
    priority: IndexerPriorityConfig,
    onChange: (IndexerPriorityConfig) -> Unit,
) {
    val rowHeightPx = with(LocalDensity.current) { 44.dp.toPx() }
    var dragging by remember(id) { mutableStateOf(false) }
    var dragY by remember(id) { mutableStateOf(0f) }
    val currentPriority by rememberUpdatedState(priority)
    val currentOnChange by rememberUpdatedState(onChange)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(if (dragging) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .pointerInput(id) {
                    detectDragGestures(
                        onDragStart = {
                            dragging = true
                            dragY = 0f
                        },
                        onDragEnd = {
                            dragging = false
                            dragY = 0f
                        },
                        onDragCancel = {
                            dragging = false
                            dragY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragY += dragAmount.y
                            val order = currentPriority.order
                            val pos = order.indexOf(id)
                            val threshold = rowHeightPx * 0.55f
                            if (dragY > threshold && pos >= 0 && pos < order.lastIndex) {
                                currentOnChange(
                                    currentPriority.copy(order = JackettConnections.moveIndexerDown(order, id)),
                                )
                                dragY = 0f
                            } else if (dragY < -threshold && pos > 0) {
                                currentOnChange(
                                    currentPriority.copy(order = JackettConnections.moveIndexerUp(order, id)),
                                )
                                dragY = 0f
                            }
                        },
                    )
                }
                .padding(horizontal = 2.dp, vertical = 4.dp),
        ) {
            Text("⋮⋮", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = "${position + 1}",
            style = MaterialTheme.typography.labelSmall,
            color = if ((position + 1) % priority.batchSize == 1 || priority.batchSize == 1) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.width(20.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            if (title != id) {
                Text(
                    text = id,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = indexerTypeText(type),
            style = MaterialTheme.typography.labelSmall,
            color = indexerTypeColor(type),
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        IconButton(
            onClick = { onChange(priority.copy(order = JackettConnections.moveIndexerToFirst(priority.order, id))) },
            enabled = position > 0,
            modifier = Modifier.size(26.dp),
        ) {
            Text("↑↑", style = MaterialTheme.typography.labelSmall)
        }
        IconButton(
            onClick = { onChange(priority.copy(order = JackettConnections.moveIndexerUp(priority.order, id))) },
            enabled = position > 0,
            modifier = Modifier.size(26.dp),
        ) {
            Text("↑", style = MaterialTheme.typography.bodySmall)
        }
        IconButton(
            onClick = { onChange(priority.copy(order = JackettConnections.moveIndexerDown(priority.order, id))) },
            enabled = position < total - 1,
            modifier = Modifier.size(26.dp),
        ) {
            Text("↓", style = MaterialTheme.typography.bodySmall)
        }
        IconButton(
            onClick = { onChange(priority.copy(order = JackettConnections.moveIndexerToLast(priority.order, id))) },
            enabled = position < total - 1,
            modifier = Modifier.size(26.dp),
        ) {
            Text("↓↓", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun indexerTypeText(type: String): String = when (type.lowercase()) {
    "public" -> localizedText("jackettIndexerTypePublic")
    "semi-private" -> localizedText("jackettIndexerTypeSemi")
    "private" -> localizedText("jackettIndexerTypePrivate")
    else -> type.ifBlank { localizedText("unknown") }
}

@Composable
private fun indexerTypeColor(type: String) = when (type.lowercase()) {
    "public" -> SuccessColor
    "semi-private" -> MaterialTheme.colorScheme.tertiary
    "private" -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun StatusRow(state: JackettConnectionState, modifier: Modifier = Modifier) {
    val color = when (state) {
        is JackettConnectionState.Running -> SuccessColor
        is JackettConnectionState.Failed -> MaterialTheme.colorScheme.error
        is JackettConnectionState.Preparing -> MaterialTheme.colorScheme.tertiary
        JackettConnectionState.Idle -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier,
    ) {
        Box(Modifier.size(8.dp).background(color, RoundedCornerShape(50)))
        if (state is JackettConnectionState.Preparing) {
            CircularProgressIndicator(Modifier.size(11.dp), strokeWidth = 2.dp)
        }
        val text = when (state) {
            JackettConnectionState.Idle -> localizedText("jackettIdle")

            is JackettConnectionState.Running -> localizedText("jackettRunning")

            is JackettConnectionState.Preparing -> localizedText(state.messageKey)

            is JackettConnectionState.Failed -> localizedText(state.messageKey) +
                (state.detail?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: "")
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
        )
    }
}
