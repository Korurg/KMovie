package com.github.korurg.feature.proxy.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.model.ProxyMode
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.proxy.ProxyHealthService
import com.github.korurg.feature.proxy.Reachability
import com.github.korurg.feature.proxy.domain.Route
import com.github.korurg.feature.settings.ui.Choice
import com.github.korurg.feature.settings.ui.SettingPicker
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.shared.speed.formatMegabitsPerSecond
import com.github.korurg.shared.speed.formatSpeedSampleMegabytes
import com.github.korurg.ui.localizedText
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.launch

private val logger = KotlinLogging.logger {}

private const val PORT_MIN = 1
private const val PORT_MAX = 65535

@Composable
internal fun ProxyServerEditor(
    server: ProxyServer,
    onChange: (ProxyServer) -> Unit,
    onRemove: () -> Unit,
    health: ProxyHealthService,
) {
    val scope = rememberCoroutineScope()
    var ping by remember(server.id) { mutableStateOf<Reachability?>(null) }
    var speed by remember(server.id) { mutableStateOf<SpeedResult?>(null) }
    var busy by remember(server.id) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        ProxyEditorHeader(server, onChange, onRemove)
        ProxyIdentityFields(server, onChange)
        ProxyAddressFields(server, onChange)
        ProxyAuthFields(server, onChange)
        ProxyCheckButtons(
            server = server,
            busy = busy,
            onPing = {
                scope.launch {
                    busy = true
                    try {
                        runCatchingCancellable { health.ping(server) }
                            .onSuccess { ping = it }
                            .onFailure { logger.error(it) { "proxy: ping check failed unexpectedly" } }
                    } finally {
                        busy = false
                    }
                }
            },
            onSpeed = {
                scope.launch {
                    busy = true
                    try {
                        runCatchingCancellable { health.speed(Route(server)) }
                            .onSuccess { speed = it }
                            .onFailure { logger.error(it) { "proxy: speed check failed unexpectedly" } }
                    } finally {
                        busy = false
                    }
                }
            },
        )
        ProxyCheckResults(ping, speed)
    }
}

@Composable
private fun ProxyEditorHeader(server: ProxyServer, onChange: (ProxyServer) -> Unit, onRemove: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Switch(
            checked = server.enabled,
            onCheckedChange = { onChange(server.copy(enabled = it)) },
        )
        Text(
            text = if (server.enabled) localizedText("proxyEnabled") else localizedText("proxyDisabled"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRemove) { Text(localizedText("proxyRemove")) }
    }
}

@Composable
private fun ProxyIdentityFields(server: ProxyServer, onChange: (ProxyServer) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = server.label,
            onValueChange = { onChange(server.copy(label = it)) },
            label = { Text(localizedText("proxyLabel")) },
            placeholder = { Text(localizedText("proxyLabelPlaceholder")) },
            singleLine = true,
            modifier = Modifier.weight(2f),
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
}

@Composable
private fun ProxyAddressFields(server: ProxyServer, onChange: (ProxyServer) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = server.host,
            onValueChange = { onChange(server.copy(host = it.trim())) },
            label = { Text(localizedText("proxyHost")) },
            singleLine = true,
            modifier = Modifier.weight(2f),
        )
        OutlinedTextField(
            value = server.port.takeIf { it > 0 }?.toString().orEmpty(),
            onValueChange = { text -> onChange(server.copy(port = text.filter(Char::isDigit).toIntOrNull() ?: 0)) },
            label = { Text(localizedText("proxyPort")) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ProxyAuthFields(server: ProxyServer, onChange: (ProxyServer) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = server.username,
            onValueChange = { onChange(server.copy(username = it)) },
            label = { Text(localizedText("proxyUsername")) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = server.password,
            onValueChange = { onChange(server.copy(password = it)) },
            label = { Text(localizedText("proxyPassword")) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.weight(1f),
        )
    }
    Text(
        text = localizedText("proxyPasswordHint"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun ProxyCheckButtons(server: ProxyServer, busy: Boolean, onPing: () -> Unit, onSpeed: () -> Unit) {
    val enabled = !busy && server.host.isNotBlank() && server.port in PORT_MIN..PORT_MAX
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(enabled = enabled, onClick = onPing) { Text(localizedText("proxyPing")) }
        OutlinedButton(enabled = enabled, onClick = onSpeed) { Text(localizedText("proxySpeed")) }
    }
}

@Composable
private fun ProxyCheckResults(ping: Reachability?, speed: SpeedResult?) {
    ping?.let { result ->
        Text(
            text = when (result) {
                is Reachability.Reachable -> localizedText("proxyPingResult", "n" to formatLatency(result.millis))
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
                is SpeedResult.Measured -> localizedText(
                    "proxySpeedResult",
                    "speed" to formatMegabitsPerSecond(result.megabitsPerSecond),
                    "bytes" to formatSpeedSampleMegabytes(result.bytes),
                    "n" to result.millis,
                )

                is SpeedResult.Failed -> localizedText("proxySpeedFailed", "detail" to result.detail.orEmpty())
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (result is SpeedResult.Measured) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.error
            },
        )
    }
}

internal fun modeTitleKey(mode: ProxyMode): String = when (mode) {
    ProxyMode.DIRECT_ONLY -> "proxyModeDirectOnly"
    ProxyMode.AUTO -> "proxyModeAuto"
    ProxyMode.PROXY_PREFERRED -> "proxyModeProxyPreferred"
}

internal fun modeDescriptionKey(mode: ProxyMode): String = when (mode) {
    ProxyMode.DIRECT_ONLY -> "proxyModeDirectOnlyDescription"
    ProxyMode.AUTO -> "proxyModeAutoDescription"
    ProxyMode.PROXY_PREFERRED -> "proxyModeProxyPreferredDescription"
}
