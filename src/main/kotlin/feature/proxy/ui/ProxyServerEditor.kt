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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.proxy.domain.ProxyServerUi
import com.github.korurg.feature.proxy.domain.Reachability
import com.github.korurg.shared.speed.SpeedResult
import com.github.korurg.shared.speed.formatMegabitsPerSecond
import com.github.korurg.shared.speed.formatSpeedSampleMegabytes
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.Choice
import com.github.korurg.ui.widgets.settings.SettingPicker

private const val PORT_MIN = 1
private const val PORT_MAX = 65535

@Composable
internal fun ProxyServerEditor(
    server: ProxyServerUi,
    check: ProxyServerCheckUiState,
    onChange: (ProxyServerUi) -> Unit,
    onRemove: () -> Unit,
    onCheck: (ProxyServerCheckKind) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        ProxyEditorHeader(server, onChange, onRemove)
        ProxyIdentityFields(server, onChange)
        ProxyAddressFields(server, onChange)
        ProxyAuthFields(server, onChange)
        ProxyCheckButtons(
            server = server,
            busy = check.busy,
            onPing = { onCheck(ProxyServerCheckKind.PING) },
            onSpeed = { onCheck(ProxyServerCheckKind.SPEED) },
        )
        ProxyCheckResults(check.ping, check.speed)
    }
}

@Composable
private fun ProxyEditorHeader(server: ProxyServerUi, onChange: (ProxyServerUi) -> Unit, onRemove: () -> Unit) {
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
private fun ProxyIdentityFields(server: ProxyServerUi, onChange: (ProxyServerUi) -> Unit) {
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
                options = ProxyServerUi.TYPES.map { Choice(it, it) },
                selected = server.type,
                onSelect = { onChange(server.copy(type = it)) },
            )
        }
    }
}

@Composable
private fun ProxyAddressFields(server: ProxyServerUi, onChange: (ProxyServerUi) -> Unit) {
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
private fun ProxyAuthFields(server: ProxyServerUi, onChange: (ProxyServerUi) -> Unit) {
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
private fun ProxyCheckButtons(server: ProxyServerUi, busy: Boolean, onPing: () -> Unit, onSpeed: () -> Unit) {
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
