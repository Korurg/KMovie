package com.github.korurg.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.data.ProxyConfig
import com.github.korurg.configuration.data.ProxyMode
import com.github.korurg.configuration.data.ProxyServer
import com.github.korurg.proxy.AddressHealth
import com.github.korurg.proxy.ProxyHealthService
import com.github.korurg.proxy.ProxyRouter
import com.github.korurg.proxy.Reachability
import com.github.korurg.proxy.SpeedResult
import com.github.korurg.proxy.domain.Route
import com.github.korurg.ui.localizedText
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.Locale

/**
 * Proxy settings: routing mode, the server list, the exclusion list and the checks.
 *
 * The page is split in two on purpose. Everything that changes routing is a draft applied
 * with a button, so typing a host does not rewrite `config.json` on every keystroke and
 * does not churn the learning; the checks are read-only and run against the saved config.
 */
@Composable
fun ProxySettingsMenu(
    configurationService: ConfigurationService = koinInject(),
    router: ProxyRouter = koinInject(),
    health: ProxyHealthService = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val saved = configurationService.appConfig.proxyConfig

    var mode by remember { mutableStateOf(saved.mode) }
    var servers by remember { mutableStateOf(saved.servers) }
    var exclusions by remember { mutableStateOf(saved.excludePatterns.joinToString("\n")) }
    var dirty by remember { mutableStateOf(false) }

    var availability by remember { mutableStateOf<List<AddressHealth>>(emptyList()) }
    var checking by remember { mutableStateOf(false) }
    var checkedOnce by remember { mutableStateOf(false) }
    var learnedRevision by remember { mutableStateOf(0) }

    fun current(): ProxyConfig = configurationService.appConfig.proxyConfig

    fun persist(next: ProxyConfig) {
        configurationService.save(appConfig = configurationService.appConfig.copy(proxyConfig = next))
    }

    fun applyDraft() {
        persist(
            current().copy(
                mode = mode,
                servers = servers,
                excludePatterns = exclusions.lines().map { it.trim() }.filter { it.isNotBlank() },
            )
        )
        // The learned routes were learned against the old list; keeping them would let a
        // deleted proxy stay "preferred" for a host.
        router.clearLearning()
        learnedRevision++
        dirty = false
    }

    fun checkAll() {
        scope.launch {
            checking = true
            availability = health.checkAll()
            checkedOnce = true
            checking = false
        }
    }

    val learned = remember(learnedRevision) { router.pastRoutes() }

    SettingsPage(
        title = localizedText("proxySettings"),
        description = localizedText("proxySettingsDescription")
    ) {
        SettingsSection(title = localizedText("proxyMode")) {
            SettingsItem(
                title = localizedText("proxyMode"),
                description = localizedText("proxyModeDescription")
            ) {
                SettingChoice(
                    options = ProxyMode.entries.map { value ->
                        Choice(value, localizedText(modeTitleKey(value)), localizedText(modeDescriptionKey(value)))
                    },
                    selected = mode,
                    onSelect = {
                        mode = it
                        dirty = true
                    },
                )
            }
        }

        SettingsSection(title = localizedText("proxyServers")) {
            Text(
                text = localizedText("proxyServersDescription"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            if (servers.isEmpty()) {
                Text(
                    text = localizedText("proxyNoServers"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            servers.forEachIndexed { index, server ->
                ProxyServerEditor(
                    server = server,
                    onChange = { updated ->
                        servers = servers.toMutableList().also { it[index] = updated }
                        dirty = true
                    },
                    onRemove = {
                        servers = servers.toMutableList().also { it.removeAt(index) }
                        dirty = true
                    },
                    health = health,
                    configurationService = configurationService,
                )
                if (index != servers.lastIndex) SettingsDivider()
            }
            Button(
                onClick = {
                    servers = servers + ProxyServer(
                        id = java.util.UUID.randomUUID().toString(),
                        host = "",
                        port = DEFAULT_HTTP_PROXY_PORT,
                    )
                    dirty = true
                },
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Text(localizedText("proxyAdd"))
            }
        }

        SettingsSection(title = localizedText("proxyExclusions")) {
            SettingsItem(
                title = localizedText("proxyExclusions"),
                description = localizedText("proxyExclusionsDescription")
            ) {
                OutlinedTextField(
                    value = exclusions,
                    onValueChange = {
                        exclusions = it
                        dirty = true
                    },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                text = localizedText("proxyLocalNote"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = { applyDraft() }, enabled = dirty) {
                    Text(localizedText("apply"))
                }
                Text(
                    text = if (dirty) localizedText("proxyUnsaved") else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }

        SettingsSection(title = localizedText("proxyAvailability")) {
            SettingsItem(
                title = localizedText("proxyAvailability"),
                description = localizedText("proxyAvailabilityDescription")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(onClick = { checkAll() }, enabled = !checking) {
                        if (checking) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(localizedText("proxyCheckAll"))
                    }
                }
                when {
                    availability.isNotEmpty() -> Column(modifier = Modifier.padding(top = 12.dp)) {
                        availability.forEach { row -> AvailabilityRow(row, router.servers()) }
                    }

                    checkedOnce -> Text(
                        text = localizedText("proxyAvailabilityEmpty"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )

                    else -> LaunchedEffect(Unit) { checkAll() }
                }
            }
        }

        SettingsSection(title = localizedText("proxyLearned")) {
            if (learned.isEmpty()) {
                Text(
                    text = localizedText("proxyLearnedEmpty"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                learned.forEach { preference ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(preference.host, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = preference.proxyLabel
                                ?.let { localizedText("proxyRouteVia").replace("{name}", it) }
                                ?: localizedText("proxyRouteDirect"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            TextButton(
                onClick = {
                    router.clearLearning()
                    learnedRevision++
                },
                enabled = learned.isNotEmpty(),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Text(localizedText("proxyForget"))
            }
        }
    }
}

@Composable
private fun ProxyServerEditor(
    server: ProxyServer,
    onChange: (ProxyServer) -> Unit,
    onRemove: () -> Unit,
    health: ProxyHealthService,
    configurationService: ConfigurationService,
) {
    val scope = rememberCoroutineScope()
    var ping by remember(server.id) { mutableStateOf<Reachability?>(null) }
    var speed by remember(server.id) { mutableStateOf<SpeedResult?>(null) }
    var busy by remember(server.id) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Switch(
                checked = server.enabled,
                onCheckedChange = { onChange(server.copy(enabled = it)) },
            )
            Text(
                text = if (server.enabled) localizedText("proxyEnabled") else localizedText("proxyDisabled"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRemove) { Text(localizedText("proxyRemove")) }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = server.label,
                onValueChange = { onChange(server.copy(label = it)) },
                label = { Text(localizedText("proxyLabel")) },
                placeholder = { Text(localizedText("proxyLabelPlaceholder")) },
                singleLine = true,
                modifier = Modifier.weight(2f)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = localizedText("proxyType"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SettingPicker(
                    options = ProxyServer.TYPES.map { Choice(it, it) },
                    selected = server.type,
                    onSelect = { onChange(server.copy(type = it)) },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = server.host,
                onValueChange = { onChange(server.copy(host = it.trim())) },
                label = { Text(localizedText("proxyHost")) },
                singleLine = true,
                modifier = Modifier.weight(2f)
            )
            OutlinedTextField(
                value = server.port.takeIf { it > 0 }?.toString().orEmpty(),
                onValueChange = { text -> onChange(server.copy(port = text.filter(Char::isDigit).toIntOrNull() ?: 0)) },
                label = { Text(localizedText("proxyPort")) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = server.username,
                onValueChange = { onChange(server.copy(username = it)) },
                label = { Text(localizedText("proxyUsername")) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = server.password,
                onValueChange = { onChange(server.copy(password = it)) },
                label = { Text(localizedText("proxyPassword")) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            text = localizedText("proxyPasswordHint"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                enabled = !busy && server.host.isNotBlank() && server.port in 1..65535,
                onClick = {
                    scope.launch {
                        busy = true
                        ping = health.ping(server)
                        busy = false
                    }
                }
            ) { Text(localizedText("proxyPing")) }
            OutlinedButton(
                enabled = !busy && server.host.isNotBlank() && server.port in 1..65535,
                onClick = {
                    scope.launch {
                        busy = true
                        speed = health.speed(Route(server))
                        busy = false
                    }
                }
            ) { Text(localizedText("proxySpeed")) }
        }

        ping?.let { result ->
            Text(
                text = when (result) {
                    is Reachability.Reachable -> localizedText("proxyPingResult")
                        .replace("{n}", formatLatency(result.millis))
                    is Reachability.Unreachable -> localizedText("proxyReachableUnreachable")
                    Reachability.NotConfigured -> localizedText("proxyReachableNotConfigured")
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (result.isReachable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        }
        speed?.let { result ->
            Text(
                text = when (result) {
                    is SpeedResult.Measured -> localizedText("proxySpeedResult")
                        .replace("{speed}", formatSpeed(result.bytesPerSecond))
                        .replace("{bytes}", formatBytes(result.bytes))
                        .replace("{n}", result.millis.toString())

                    is SpeedResult.Failed -> localizedText("proxySpeedFailed")
                        .replace("{detail}", result.detail.orEmpty())
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (result is SpeedResult.Measured) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun AvailabilityRow(row: AddressHealth, servers: List<ProxyServer>) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(row.target.label, style = MaterialTheme.typography.bodyMedium)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (row.target.local) {
                Text(
                    text = localizedText("proxyDirectLocal"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ReachabilityLabel(localizedText("proxyAvailabilityDirect"), row.direct)
                row.viaProxy.entries.forEach { (id, reachability) ->
                    val name = servers.firstOrNull { it.id == id }?.displayName.orEmpty()
                    ReachabilityLabel(name.ifEmpty { localizedText("proxyAvailabilityProxy") }, reachability)
                }
            }
        }
        if (!row.target.local && row.viaProxy.isEmpty()) {
            Text(
                text = localizedText("proxyLocalNote"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReachabilityLabel(label: String, reachability: Reachability) {
    val (text, color) = when (reachability) {
        is Reachability.Reachable -> "$label · ${formatLatency(reachability.millis)}" to MaterialTheme.colorScheme.primary
        is Reachability.Unreachable -> "$label · ${localizedText("proxyReachableUnreachable")}" to MaterialTheme.colorScheme.error
        Reachability.NotConfigured -> "$label · ${localizedText("proxyReachableNotConfigured")}" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = color)
}

private fun modeTitleKey(mode: ProxyMode): String = when (mode) {
    ProxyMode.DIRECT_ONLY -> "proxyModeDirectOnly"
    ProxyMode.AUTO -> "proxyModeAuto"
    ProxyMode.PROXY_PREFERRED -> "proxyModeProxyPreferred"
}

private fun modeDescriptionKey(mode: ProxyMode): String = when (mode) {
    ProxyMode.DIRECT_ONLY -> "proxyModeDirectOnlyDescription"
    ProxyMode.AUTO -> "proxyModeAutoDescription"
    ProxyMode.PROXY_PREFERRED -> "proxyModeProxyPreferredDescription"
}

/**
 * A loopback proxy connects in well under a millisecond. Reporting that as "0 ms" reads
 * like a broken measurement, so it is spelled out.
 */
internal fun formatLatency(millis: Long): String = if (millis < 1) "<1 ms" else "$millis ms"

internal fun formatSpeed(bytesPerSecond: Long): String =
    String.format(Locale.ROOT, "%.1f", bytesPerSecond / 1024.0 / 1024.0)

internal fun formatBytes(bytes: Long): String =
    String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0)

private const val DEFAULT_HTTP_PROXY_PORT = 8080
