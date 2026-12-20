package com.github.korurg.feature.jackett.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.jackett.domain.FlareSolverrModeUi
import com.github.korurg.feature.jackett.domain.FlareSolverrSettingsUi
import com.github.korurg.feature.jackett.domain.JackettConnectionUi
import com.github.korurg.feature.jackett.domain.JackettProxyChoice
import com.github.korurg.feature.jackett.domain.JackettProxyRules
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.Choice
import com.github.korurg.ui.widgets.settings.SettingPicker

private const val PORT_DIGITS = 5
private const val PORT_MIN = 1
private const val PORT_MAX = 65535
private const val TMPFS_DIGITS = 5
private const val TMPFS_MIN_MB = 16
private const val TMPFS_MAX_MB = 8192

@Composable
internal fun RemoteFields(connection: JackettConnectionUi.Remote, onChange: (JackettConnectionUi.Remote) -> Unit) {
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
internal fun DockerFields(connection: JackettConnectionUi.Docker, onChange: (JackettConnectionUi.Docker) -> Unit) {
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
                parsePort(text)?.let { port -> onChange(connection.copy(port = port)) }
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
internal fun ProxyFields(
    connection: JackettConnectionUi.Docker,
    proxyServers: List<JackettProxyChoice>,
    onChange: (JackettConnectionUi.Docker) -> Unit,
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
        if (selectedProxy != null &&
            JackettProxyRules.isLoopback(selectedProxy.host) &&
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
internal fun FlareSolverrFields(fs: FlareSolverrSettingsUi, onChange: (FlareSolverrSettingsUi) -> Unit) {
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
    FlareSolverrModeButtons(fs, onChange)
    if (fs.mode == FlareSolverrModeUi.DOCKER) {
        FlareSolverrDockerFields(fs, onChange)
    } else {
        FlareSolverrRemoteField(fs, onChange)
    }
}

@Composable
private fun FlareSolverrModeButtons(fs: FlareSolverrSettingsUi, onChange: (FlareSolverrSettingsUi) -> Unit) {
    Row(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = { onChange(fs.copy(mode = FlareSolverrModeUi.DOCKER)) },
            enabled = fs.mode != FlareSolverrModeUi.DOCKER,
        ) {
            Text(localizedText("flaresolverrModeDocker"))
        }
        OutlinedButton(
            onClick = { onChange(fs.copy(mode = FlareSolverrModeUi.REMOTE)) },
            enabled = fs.mode != FlareSolverrModeUi.REMOTE,
        ) {
            Text(localizedText("flaresolverrModeRemote"))
        }
    }
}

@Composable
private fun FlareSolverrDockerFields(fs: FlareSolverrSettingsUi, onChange: (FlareSolverrSettingsUi) -> Unit) {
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
                parsePort(text)?.let { port -> onChange(fs.copy(port = port)) }
            },
            label = { Text(localizedText("jackettPort")) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = fs.tmpfsMb.toString(),
            onValueChange = { text ->
                text.filter(Char::isDigit).take(TMPFS_DIGITS).toIntOrNull()
                    ?.takeIf { it in TMPFS_MIN_MB..TMPFS_MAX_MB }
                    ?.let { mb -> onChange(fs.copy(tmpfsMb = mb)) }
            },
            label = { Text(localizedText("flaresolverrTmpfs")) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun FlareSolverrRemoteField(fs: FlareSolverrSettingsUi, onChange: (FlareSolverrSettingsUi) -> Unit) {
    OutlinedTextField(
        value = fs.url,
        onValueChange = { onChange(fs.copy(url = it.trim())) },
        label = { Text(localizedText("flaresolverrUrl")) },
        placeholder = { Text(FlareSolverrSettingsUi.CONFIG_URL) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
}

private fun parsePort(text: String): Int? = text.filter(Char::isDigit)
    .take(PORT_DIGITS)
    .toIntOrNull()
    ?.takeIf { it in PORT_MIN..PORT_MAX }
