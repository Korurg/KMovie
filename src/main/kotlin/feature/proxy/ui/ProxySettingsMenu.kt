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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.ProxyMode
import com.github.korurg.feature.proxy.HttpClientFactory
import com.github.korurg.feature.proxy.ProxyHealthService
import com.github.korurg.feature.proxy.ProxyRouter
import com.github.korurg.feature.settings.ui.Choice
import com.github.korurg.feature.settings.ui.SettingChoice
import com.github.korurg.feature.settings.ui.SettingsDivider
import com.github.korurg.feature.settings.ui.SettingsItem
import com.github.korurg.feature.settings.ui.SettingsPage
import com.github.korurg.feature.settings.ui.SettingsSection
import com.github.korurg.ui.localizedText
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
fun ProxySettingsMenu(
    configurationService: ConfigurationService = koinInject(),
    router: ProxyRouter = koinInject(),
    health: ProxyHealthService = koinInject(),
    factory: HttpClientFactory = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val state = remember(configurationService, router, health, factory, scope) {
        ProxySettingsState(configurationService, router, health, factory, scope)
    }
    SettingsPage(
        title = localizedText("proxySettings"),
        description = localizedText("proxySettingsDescription"),
    ) {
        ProxyModeSection(state)
        ProxyServersSection(state, health)
        ProxyExclusionsSection(state)
        ProxyAvailabilitySection(state)
        ProxyLearnedSection(state)
    }
}

@Composable
private fun ProxyModeSection(state: ProxySettingsState) {
    SettingsSection(title = localizedText("proxyMode")) {
        SettingsItem(
            title = localizedText("proxyMode"),
            description = localizedText("proxyModeDescription"),
        ) {
            SettingChoice(
                options = ProxyMode.entries.map { value ->
                    Choice(value, localizedText(modeTitleKey(value)), localizedText(modeDescriptionKey(value)))
                },
                selected = state.mode,
                onSelect = state::updateMode,
            )
        }
    }
}

@Composable
private fun ProxyServersSection(state: ProxySettingsState, health: ProxyHealthService) {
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
                onChange = { updated -> state.updateServer(index, updated) },
                onRemove = { state.removeServer(index) },
                health = health,
            )
            if (index != state.servers.lastIndex) SettingsDivider()
        }
        Button(
            onClick = state::addServer,
            modifier = Modifier.padding(top = 12.dp),
        ) {
            Text(localizedText("proxyAdd"))
        }
    }
}

@Composable
private fun ProxyExclusionsSection(state: ProxySettingsState) {
    SettingsSection(title = localizedText("proxyExclusions")) {
        SettingsItem(
            title = localizedText("proxyExclusions"),
            description = localizedText("proxyExclusionsDescription"),
        ) {
            OutlinedTextField(
                value = state.exclusions,
                onValueChange = state::updateExclusions,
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
private fun ProxyAvailabilitySection(state: ProxySettingsState) {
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
                Button(onClick = state::checkAll, enabled = !state.checking) {
                    if (state.checking) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(localizedText("proxyCheckAll"))
                }
            }
            when {
                state.availability.isNotEmpty() -> Column(modifier = Modifier.padding(top = 12.dp)) {
                    state.availability.forEach { row -> AvailabilityRow(row, state.routeServers()) }
                }

                state.checkedOnce -> Text(
                    text = localizedText("proxyAvailabilityEmpty"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )

                else -> LaunchedEffect(Unit) { state.checkAll() }
            }
        }
    }
}

@Composable
private fun ProxyLearnedSection(state: ProxySettingsState) {
    SettingsSection(title = localizedText("proxyLearned")) {
        if (state.learned.isEmpty()) {
            Text(
                text = localizedText("proxyLearnedEmpty"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.learned.forEach { preference ->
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
            onClick = state::forgetLearned,
            enabled = state.learned.isNotEmpty(),
            modifier = Modifier.padding(top = 4.dp),
        ) {
            Text(localizedText("proxyForget"))
        }
    }
}
