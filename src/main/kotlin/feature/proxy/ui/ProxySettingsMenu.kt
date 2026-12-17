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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.ProxyConfig
import com.github.korurg.configuration.model.ProxyMode
import com.github.korurg.configuration.model.ProxyServer
import com.github.korurg.feature.proxy.AddressHealth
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
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.util.UUID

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
    val saved = configurationService.appConfig.proxyConfig

    var mode by remember { mutableStateOf(saved.mode) }
    var servers by remember { mutableStateOf(saved.servers) }
    var exclusions by remember { mutableStateOf(saved.excludePatterns.joinToString("\n")) }

    var availability by remember { mutableStateOf<List<AddressHealth>>(emptyList()) }
    var checking by remember { mutableStateOf(false) }
    var checkedOnce by remember { mutableStateOf(false) }
    var learnedRevision by remember { mutableStateOf(0) }

    fun current(): ProxyConfig = configurationService.appConfig.proxyConfig

    fun persist(next: ProxyConfig) {
        configurationService.save(appConfig = configurationService.appConfig.copy(proxyConfig = next))
        // A pinned client keeps the old credentials and type in its key: after an
        // edit, the next manual check must build a client from the new settings.
        factory.invalidatePinned()
    }

    /**
     * Saves the draft now. Called from every editor, so nothing is lost by leaving the
     * page or closing the window before pressing anything else.
     */
    fun saveDraft(clearLearning: Boolean = false) {
        persist(
            current().copy(
                mode = mode,
                servers = servers,
                excludePatterns = exclusions.lines().map { it.trim() }.filter { it.isNotBlank() },
            ),
        )
        if (clearLearning) {
            // Learned routes were learned against the old server list; keeping them
            // would let a removed proxy stay "preferred" for a host.
            router.clearLearning()
            learnedRevision++
        }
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
        description = localizedText("proxySettingsDescription"),
    ) {
        SettingsSection(title = localizedText("proxyMode")) {
            SettingsItem(
                title = localizedText("proxyMode"),
                description = localizedText("proxyModeDescription"),
            ) {
                SettingChoice(
                    options = ProxyMode.entries.map { value ->
                        Choice(value, localizedText(modeTitleKey(value)), localizedText(modeDescriptionKey(value)))
                    },
                    selected = mode,
                    onSelect = {
                        mode = it
                        saveDraft()
                    },
                )
            }
        }

        SettingsSection(title = localizedText("proxyServers")) {
            Text(
                text = localizedText("proxyServersDescription"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp),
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
                        saveDraft(clearLearning = updated.enabled != server.enabled)
                    },
                    onRemove = {
                        servers = servers.toMutableList().also { it.removeAt(index) }
                        saveDraft(clearLearning = true)
                    },
                    health = health,
                    configurationService = configurationService,
                )
                if (index != servers.lastIndex) SettingsDivider()
            }
            Button(
                onClick = {
                    servers = servers + ProxyServer(
                        id = UUID.randomUUID().toString(),
                        host = "",
                        port = DEFAULT_HTTP_PROXY_PORT,
                    )
                    saveDraft(clearLearning = true)
                },
                modifier = Modifier.padding(top = 12.dp),
            ) {
                Text(localizedText("proxyAdd"))
            }
        }

        SettingsSection(title = localizedText("proxyExclusions")) {
            SettingsItem(
                title = localizedText("proxyExclusions"),
                description = localizedText("proxyExclusionsDescription"),
            ) {
                OutlinedTextField(
                    value = exclusions,
                    onValueChange = {
                        exclusions = it
                        saveDraft()
                    },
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
                        modifier = Modifier.padding(top = 12.dp),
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
                onClick = {
                    router.clearLearning()
                    learnedRevision++
                },
                enabled = learned.isNotEmpty(),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Text(localizedText("proxyForget"))
            }
        }
    }
}
