package com.github.korurg.feature.proxy.ui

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.proxy.domain.HostPreference
import com.github.korurg.feature.proxy.domain.ProxyModeOption
import com.github.korurg.feature.proxy.domain.ProxyServerUi
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.Choice
import com.github.korurg.ui.widgets.settings.SettingChoice
import com.github.korurg.ui.widgets.settings.SettingsDivider
import com.github.korurg.ui.widgets.settings.SettingsErrorMessage
import com.github.korurg.ui.widgets.settings.SettingsItem
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection
import org.koin.compose.koinInject

/**
 * Proxy settings: routing mode, the server list, the exclusion list and the checks.
 *
 * Routing settings are written as they are edited: a text field commits on every change,
 * a picker on every click. There is no "Apply" step to forget. A field edits a draft and
 * the draft is persisted on each change, so the file on disk is always what the screen
 * shows; the learning is cleared only when the set of servers actually changes, not on
 * every keystroke, so it is not churned by typing a host name.
 *
 * The checks are read-only and run against the saved config.
 */
@Composable
fun ProxySettingsMenu() {
    val stateHolder: ProxySettingsStateHolder = koinInject()
    val state by stateHolder.state.collectAsState()
    LaunchedEffect(Unit) {
        stateHolder.onScreenEntered()
    }
    SettingsPage(
        title = localizedText("proxySettings"),
        description = localizedText("proxySettingsDescription"),
    ) {
        SettingsErrorMessage(state.messageKey)
        ProxyModeSection(mode = state.mode, onModeSelect = stateHolder::onModeSelected)
        ProxyServersSection(
            state = state,
            onServerChange = stateHolder::onServerChanged,
            onServerRemove = stateHolder::onServerRemoved,
            onServerCheck = { server, kind ->
                when (kind) {
                    ProxyServerCheckKind.PING -> stateHolder.onPing(server)
                    ProxyServerCheckKind.SPEED -> stateHolder.onSpeed(server)
                }
            },
            onAddServer = stateHolder::onAddServer,
        )
        ProxyExclusionsSection(
            exclusions = state.exclusions,
            onExclusionsChange = stateHolder::onExclusionsChanged,
        )
        ProxyAvailabilitySection(state = state, onCheckAll = stateHolder::onCheckAll)
        ProxyLearnedSection(learned = state.learned, onForget = stateHolder::onForgetLearned)
    }
}

@Composable
private fun ProxyModeSection(mode: ProxyModeOption, onModeSelect: (ProxyModeOption) -> Unit) {
    SettingsSection(title = localizedText("proxyMode")) {
        SettingsItem(
            title = localizedText("proxyMode"),
            description = localizedText("proxyModeDescription"),
        ) {
            SettingChoice(
                options = ProxyModeOption.entries.map { value ->
                    Choice(
                        value,
                        localizedText(modeTitleKey(value)),
                        localizedText(modeDescriptionKey(value)),
                    )
                },
                selected = mode,
                onSelect = onModeSelect,
            )
        }
    }
}

@Composable
private fun ProxyServersSection(
    state: ProxySettingsUiState,
    onServerChange: (Int, ProxyServerUi) -> Unit,
    onServerRemove: (Int) -> Unit,
    onServerCheck: (ProxyServerUi, ProxyServerCheckKind) -> Unit,
    onAddServer: () -> Unit,
) {
    SettingsSection(title = localizedText("proxyServers")) {
        Text(
            text = localizedText("proxyServersDescription"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        if (state.servers.isEmpty()) {
            Text(
                text = localizedText("proxyNoServers"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.servers.forEachIndexed { index, server ->
            ProxyServerEditor(
                server = server,
                check = state.checks[server.id] ?: ProxyServerCheckUiState(),
                onChange = { updated -> onServerChange(index, updated) },
                onRemove = { onServerRemove(index) },
                onCheck = { kind -> onServerCheck(server, kind) },
            )
            if (index != state.servers.lastIndex) SettingsDivider()
        }
        Button(
            onClick = onAddServer,
            modifier = Modifier.padding(top = 12.dp),
        ) {
            Text(localizedText("proxyAdd"))
        }
    }
}

@Composable
private fun ProxyExclusionsSection(exclusions: String, onExclusionsChange: (String) -> Unit) {
    SettingsSection(title = localizedText("proxyExclusions")) {
        SettingsItem(
            title = localizedText("proxyExclusions"),
            description = localizedText("proxyExclusionsDescription"),
        ) {
            OutlinedTextField(
                value = exclusions,
                onValueChange = onExclusionsChange,
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text(
            text = localizedText("proxyLocalNote"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun ProxyAvailabilitySection(state: ProxySettingsUiState, onCheckAll: () -> Unit) {
    SettingsSection(title = localizedText("proxyAvailability")) {
        SettingsItem(
            title = localizedText("proxyAvailability"),
            description = localizedText("proxyAvailabilityDescription"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(onClick = onCheckAll, enabled = !state.checking) {
                    if (state.checking) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(localizedText("proxyCheckAll"))
                }
            }
            if (state.availability.isNotEmpty()) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    state.availability.forEach { row -> AvailabilityRow(row, state.servers) }
                }
            } else if (state.checkedOnce) {
                Text(
                    text = localizedText("proxyAvailabilityEmpty"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun ProxyLearnedSection(learned: List<HostPreference>, onForget: () -> Unit) {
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(preference.host, style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = preference.proxyLabel
                            ?.let { localizedText("proxyRouteVia", "name" to it) }
                            ?: localizedText("proxyRouteDirect"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        TextButton(
            onClick = onForget,
            enabled = learned.isNotEmpty(),
            modifier = Modifier.padding(top = 4.dp),
        ) {
            Text(localizedText("proxyForget"))
        }
    }
}
