package com.github.korurg.feature.torrserver.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.settings.ui.SettingsDivider
import com.github.korurg.feature.settings.ui.SettingsItem
import com.github.korurg.feature.settings.ui.SettingsPage
import com.github.korurg.feature.settings.ui.SettingsSection
import com.github.korurg.feature.torrents.ui.TorrServerStatusRow
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.ui.localizedText
import org.koin.compose.koinInject

private const val PORT_DIGITS = 5
private const val LIFETIME_DIGITS = 2
private const val DAYS_DIGITS = 3

@Composable
fun TorrServerSettingsMenu(
    configurationService: ConfigurationService = koinInject(),
    service: TorrServerService = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val state = remember(configurationService, service, scope) {
        TorrServerSettingsState(configurationService, service, scope)
    }
    val serverState by service.state.collectAsState()
    SettingsPage(
        title = localizedText("torrServerSettings"),
        description = localizedText("torrServerSettingsDescription"),
    ) {
        ContainerSection(state)
        CacheSection(state)
        SeedingSection(state)
        PathsSection(state)
        ApplySection(state, serverState)
    }
    if (state.warningOpen) {
        SeedingWarningDialog(state)
    }
}

@Composable
private fun ContainerSection(state: TorrServerSettingsState) {
    val parsed = state.parsed
    SettingsSection(title = localizedText("torrServerContainer")) {
        SettingsItem(
            title = localizedText("torrServerManageContainer"),
            description = localizedText("torrServerManageContainerDescription"),
        ) {
            Switch(
                checked = state.draft.manageContainer,
                onCheckedChange = state::setManageContainer,
            )
        }
        if (state.draft.manageContainer) {
            SettingsDivider()
            SettingsItem(
                title = localizedText("torrServerImage"),
                description = localizedText("torrServerImageDescription"),
            ) {
                OutlinedTextField(
                    value = state.draft.image,
                    onValueChange = { state.draft = state.draft.copy(image = it.trim()) },
                    singleLine = true,
                    isError = !parsed.imageValid,
                    supportingText = if (!parsed.imageValid) {
                        { Text(localizedText("torrServerImageInvalid")) }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        SettingsDivider()
        SettingsItem(
            title = localizedText("torrServerPort"),
            description = localizedText("torrServerPortDescription"),
        ) {
            OutlinedTextField(
                value = state.draft.port,
                onValueChange = {
                    state.draft = state.draft.copy(port = it.filter(Char::isDigit).take(PORT_DIGITS))
                },
                singleLine = true,
                isError = !parsed.portValid,
                suffix = { Text(localizedText("torrServerPortShort")) },
                supportingText = if (!parsed.portValid) {
                    { Text(localizedText("torrServerPortInvalid")) }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CacheSection(state: TorrServerSettingsState) {
    val parsed = state.parsed
    SettingsSection(title = localizedText("torrServerCache")) {
        SettingsItem(
            title = localizedText("torrServerCachePerTorrent"),
            description = localizedText("torrServerCachePerTorrentDescription"),
        ) {
            NumberField(
                value = state.draft.cachePerTorrent,
                onValueChange = { state.draft = state.draft.copy(cachePerTorrent = it) },
                suffix = localizedText("torrServerGigabyteShort"),
                isError = !parsed.perTorrentValid,
            )
        }
        SettingsDivider()
        SettingsItem(
            title = localizedText("torrServerCacheGlobal"),
            description = localizedText("torrServerCacheGlobalDescription"),
        ) {
            NumberField(
                value = state.draft.cacheGlobal,
                onValueChange = { state.draft = state.draft.copy(cacheGlobal = it) },
                suffix = localizedText("torrServerGigabyteShort"),
                isError = !parsed.globalValid,
                enabled = false,
            )
        }
        SettingsDivider()
        SettingsItem(
            title = localizedText("torrServerLifetime"),
            description = localizedText("torrServerLifetimeDescription"),
        ) {
            NumberField(
                value = state.draft.lifetime,
                onValueChange = {
                    state.draft = state.draft.copy(
                        lifetime = it.filter(Char::isDigit).take(LIFETIME_DIGITS),
                    )
                },
                suffix = localizedText("torrServerSecondShort"),
                isError = !parsed.lifetimeValid,
            )
        }
        SettingsDivider()
        CacheDeleteOlderThanItem(state)
    }
}

@Composable
private fun CacheDeleteOlderThanItem(state: TorrServerSettingsState) {
    SettingsItem(
        title = localizedText("torrServerDeleteOlderThan"),
        description = localizedText("torrServerDeleteOlderThanDescription"),
    ) {
        NumberField(
            value = state.draft.deleteOlderThanDays,
            onValueChange = {
                state.draft = state.draft.copy(
                    deleteOlderThanDays = it.filter(Char::isDigit).take(DAYS_DIGITS),
                )
            },
            suffix = localizedText("torrServerDayShort"),
            isError = !state.parsed.deleteOlderThanValid,
        )
    }
}

@Composable
private fun SeedingSection(state: TorrServerSettingsState) {
    SettingsSection(title = localizedText("torrServerSeeding")) {
        SettingsItem(
            title = localizedText("torrServerSeeding"),
            description = localizedText("torrServerSeedingDescription"),
        ) {
            Switch(
                checked = state.draft.seeding,
                onCheckedChange = state::setSeeding,
            )
        }
    }
}

@Composable
private fun PathsSection(state: TorrServerSettingsState) {
    val parsed = state.parsed
    SettingsSection(title = localizedText("torrServerPaths")) {
        SettingsItem(
            title = localizedText("torrServerCachePath"),
            description = localizedText("torrServerCachePathDescription"),
        ) {
            PathField(
                value = state.draft.cachePath,
                onValueChange = { state.draft = state.draft.copy(cachePath = it) },
                isError = !parsed.cachePathValid,
                resolve = state::resolvePath,
            )
        }
        SettingsDivider()
        SettingsItem(
            title = localizedText("torrServerConfigPath"),
            description = localizedText("torrServerConfigPathDescription"),
        ) {
            PathField(
                value = state.draft.configPath,
                onValueChange = { state.draft = state.draft.copy(configPath = it) },
                isError = !parsed.configPathValid,
                resolve = state::resolvePath,
            )
        }
    }
}

@Composable
private fun ApplySection(state: TorrServerSettingsState, serverState: TorrServerState) {
    SettingsSection(title = localizedText("torrServerApply")) {
        val pendingContainer = state.pendingContainer
        val pendingLive = state.pendingLive
        Text(
            text = localizedText(
                if (pendingContainer != null) {
                    "torrServerApplyDescription"
                } else {
                    "torrServerLiveApplyDescription"
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = if (pendingContainer != null) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        ApplyActionsRow(state)
        if (pendingContainer != null && pendingLive != null) {
            // Both groups changed: recreating the container applies the live fields too.
            Text(
                text = localizedText("torrServerApplyBothHint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Box(Modifier.padding(top = 10.dp)) { TorrServerStatusRow(serverState) }
        ApplyMessage(state)
    }
}

@Composable
private fun ApplyActionsRow(state: TorrServerSettingsState) {
    Row(
        modifier = Modifier.padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            enabled = state.pending != null && !state.applying,
            onClick = state::applyPending,
        ) {
            Text(
                localizedText(
                    if (state.pendingContainer != null) "torrServerApply" else "torrServerApplyLive",
                ),
            )
        }
        if (state.applying) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun ApplyMessage(state: TorrServerSettingsState) {
    state.messageKey?.let { key ->
        Text(
            text = localizedText(key) +
                state.messageDetail?.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun SeedingWarningDialog(state: TorrServerSettingsState) {
    AlertDialog(
        onDismissRequest = { state.warningOpen = false },
        title = { Text(localizedText("torrServerSeedingWarningTitle")) },
        text = { Text(localizedText("torrServerSeedingWarning")) },
        confirmButton = {
            TextButton(onClick = state::disableSeeding) {
                Text(localizedText("torrServerSeedingWarningDisable"))
            }
        },
        dismissButton = {
            TextButton(onClick = { state.warningOpen = false }) {
                Text(localizedText("torrServerSeedingWarningKeep"))
            }
        },
    )
}
