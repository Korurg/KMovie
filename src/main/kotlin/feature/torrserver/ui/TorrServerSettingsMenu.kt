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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.torrserver.ui.components.TorrServerStatusRow
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.SettingsDivider
import com.github.korurg.ui.widgets.settings.SettingsItem
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection
import org.koin.compose.koinInject

private const val PORT_DIGITS = 5
private const val LIFETIME_DIGITS = 2
private const val DAYS_DIGITS = 3

@Composable
fun TorrServerSettingsMenu() {
    val stateHolder: TorrServerSettingsStateHolder = koinInject()
    val state by stateHolder.state.collectAsState()
    val actions = remember(stateHolder) {
        TorrServerSettingsActions(
            onManageContainerChanged = stateHolder::onManageContainerChanged,
            onDraftChanged = stateHolder::onDraftChanged,
            onSeedingChanged = stateHolder::onSeedingChanged,
            onApply = stateHolder::onApply,
            onWarningDismissed = stateHolder::onWarningDismissed,
            onDisableSeeding = stateHolder::onDisableSeeding,
        )
    }
    SettingsPage(
        title = localizedText("torrServerSettings"),
        description = localizedText("torrServerSettingsDescription"),
    ) {
        ContainerSection(state, actions)
        CacheSection(state, actions)
        SeedingSection(state, actions)
        PathsSection(state, actions)
        ApplySection(state, actions)
    }
    if (state.warningOpen) {
        SeedingWarningDialog(actions)
    }
}

@Composable
private fun ContainerSection(state: TorrServerSettingsUiState, actions: TorrServerSettingsActions) {
    val parsed = state.parsed
    SettingsSection(title = localizedText("torrServerContainer")) {
        SettingsItem(
            title = localizedText("torrServerManageContainer"),
            description = localizedText("torrServerManageContainerDescription"),
        ) {
            Switch(
                checked = state.draft.manageContainer,
                onCheckedChange = actions.onManageContainerChanged,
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
                    onValueChange = { value -> actions.onDraftChanged(state.draft.copy(image = value.trim())) },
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
                onValueChange = { value ->
                    actions.onDraftChanged(
                        state.draft.copy(port = value.filter(Char::isDigit).take(PORT_DIGITS)),
                    )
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
private fun CacheSection(state: TorrServerSettingsUiState, actions: TorrServerSettingsActions) {
    val parsed = state.parsed
    SettingsSection(title = localizedText("torrServerCache")) {
        SettingsItem(
            title = localizedText("torrServerCachePerTorrent"),
            description = localizedText("torrServerCachePerTorrentDescription"),
        ) {
            NumberField(
                value = state.draft.cachePerTorrent,
                onValueChange = { value -> actions.onDraftChanged(state.draft.copy(cachePerTorrent = value)) },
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
                onValueChange = {},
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
                onValueChange = { value ->
                    actions.onDraftChanged(
                        state.draft.copy(lifetime = value.filter(Char::isDigit).take(LIFETIME_DIGITS)),
                    )
                },
                suffix = localizedText("torrServerSecondShort"),
                isError = !parsed.lifetimeValid,
            )
        }
        SettingsDivider()
        CacheDeleteOlderThanItem(state, actions)
    }
}

@Composable
private fun CacheDeleteOlderThanItem(state: TorrServerSettingsUiState, actions: TorrServerSettingsActions) {
    SettingsItem(
        title = localizedText("torrServerDeleteOlderThan"),
        description = localizedText("torrServerDeleteOlderThanDescription"),
    ) {
        NumberField(
            value = state.draft.deleteOlderThanDays,
            onValueChange = { value ->
                actions.onDraftChanged(
                    state.draft.copy(
                        deleteOlderThanDays = value.filter(Char::isDigit).take(DAYS_DIGITS),
                    ),
                )
            },
            suffix = localizedText("torrServerDayShort"),
            isError = !state.parsed.deleteOlderThanValid,
        )
    }
}

@Composable
private fun SeedingSection(state: TorrServerSettingsUiState, actions: TorrServerSettingsActions) {
    SettingsSection(title = localizedText("torrServerSeeding")) {
        SettingsItem(
            title = localizedText("torrServerSeeding"),
            description = localizedText("torrServerSeedingDescription"),
        ) {
            Switch(
                checked = state.draft.seeding,
                onCheckedChange = actions.onSeedingChanged,
            )
        }
    }
}

@Composable
private fun PathsSection(state: TorrServerSettingsUiState, actions: TorrServerSettingsActions) {
    val parsed = state.parsed
    SettingsSection(title = localizedText("torrServerPaths")) {
        SettingsItem(
            title = localizedText("torrServerCachePath"),
            description = localizedText("torrServerCachePathDescription"),
        ) {
            PathField(
                value = state.draft.cachePath,
                onValueChange = { value -> actions.onDraftChanged(state.draft.copy(cachePath = value)) },
                isError = !parsed.cachePathValid,
                resolvedPath = state.resolvedCachePath,
            )
        }
        SettingsDivider()
        SettingsItem(
            title = localizedText("torrServerConfigPath"),
            description = localizedText("torrServerConfigPathDescription"),
        ) {
            PathField(
                value = state.draft.configPath,
                onValueChange = { value -> actions.onDraftChanged(state.draft.copy(configPath = value)) },
                isError = !parsed.configPathValid,
                resolvedPath = state.resolvedConfigPath,
            )
        }
    }
}

@Composable
private fun ApplySection(state: TorrServerSettingsUiState, actions: TorrServerSettingsActions) {
    SettingsSection(title = localizedText("torrServerApply")) {
        val pendingContainer = state.pendingContainer
        val pendingLive = state.pendingLive
        Text(
            text = localizedText(
                if (pendingContainer) {
                    "torrServerApplyDescription"
                } else {
                    "torrServerLiveApplyDescription"
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = if (pendingContainer) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        ApplyActionsRow(state, actions)
        if (pendingContainer && pendingLive) {
            // Both groups changed: recreating the container applies the live fields too.
            Text(
                text = localizedText("torrServerApplyBothHint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Box(Modifier.padding(top = 10.dp)) { TorrServerStatusRow(state.serverState) }
        ApplyMessage(state)
    }
}

@Composable
private fun ApplyActionsRow(state: TorrServerSettingsUiState, actions: TorrServerSettingsActions) {
    Row(
        modifier = Modifier.padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            enabled = state.pending && !state.applying,
            onClick = actions.onApply,
        ) {
            Text(
                localizedText(
                    if (state.pendingContainer) "torrServerApply" else "torrServerApplyLive",
                ),
            )
        }
        if (state.applying) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun ApplyMessage(state: TorrServerSettingsUiState) {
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
private fun SeedingWarningDialog(actions: TorrServerSettingsActions) {
    AlertDialog(
        onDismissRequest = actions.onWarningDismissed,
        title = { Text(localizedText("torrServerSeedingWarningTitle")) },
        text = { Text(localizedText("torrServerSeedingWarning")) },
        confirmButton = {
            TextButton(onClick = actions.onDisableSeeding) {
                Text(localizedText("torrServerSeedingWarningDisable"))
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onWarningDismissed) {
                Text(localizedText("torrServerSeedingWarningKeep"))
            }
        },
    )
}
