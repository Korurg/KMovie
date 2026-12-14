package com.github.korurg.feature.torrserver.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.TorrServerConfig
import com.github.korurg.feature.settings.ui.SettingsDivider
import com.github.korurg.feature.settings.ui.SettingsItem
import com.github.korurg.feature.settings.ui.SettingsPage
import com.github.korurg.feature.settings.ui.SettingsSection
import com.github.korurg.feature.torrents.ui.TorrServerStatusRow
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.feature.torrserver.domain.torrServerRequiresContainerRecreate
import com.github.korurg.ui.localizedText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun TorrServerSettingsMenu(
    configurationService: ConfigurationService = koinInject(),
    service: TorrServerService = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val saved = configurationService.appConfig.torrServerConfig
    var draft by remember { mutableStateOf(Draft.from(saved)) }
    val state by service.state.collectAsState()
    var warningOpen by remember { mutableStateOf(false) }
    var messageKey by remember { mutableStateOf<String?>(null) }
    var messageDetail by remember { mutableStateOf<String?>(null) }
    var applying by remember { mutableStateOf(false) }

    val parsed = ParsedDraft.of(draft, saved)
    val pending = parsed.config.takeIf { parsed.allValid && it != saved }
    // Image, port, folders and the manage flag live in the container, so changing
    // them recreates it. Cache, TTL and seeding go through REST without a restart.
    val pendingContainer = pending?.takeIf { torrServerRequiresContainerRecreate(saved, it) }
    val pendingLive = pending?.takeIf { !torrServerRequiresContainerRecreate(saved, it) }

    fun persist(next: TorrServerConfig) {
        configurationService.save(
            appConfig = configurationService.appConfig.copy(torrServerConfig = next),
        )
    }

    fun applyLive() {
        scope.launch {
            service.applyLiveSettings()
                .onSuccess {
                    messageKey = "torrServerLiveApplied"
                    messageDetail = null
                }
                .onFailure {
                    messageKey = "torrServerApplyFailed"
                    messageDetail = it.message
                }
        }
    }

    SettingsPage(
        title = localizedText("torrServerSettings"),
        description = localizedText("torrServerSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("torrServerContainer")) {
            SettingsItem(
                title = localizedText("torrServerManageContainer"),
                description = localizedText("torrServerManageContainerDescription"),
            ) {
                Switch(
                    checked = draft.manageContainer,
                    onCheckedChange = { value ->
                        draft = draft.copy(manageContainer = value)
                        persist(saved.copy(manageContainer = value))
                        scope.launch { service.ensureRunning() }
                    },
                )
            }
            if (draft.manageContainer) {
                SettingsDivider()
                SettingsItem(
                    title = localizedText("torrServerImage"),
                    description = localizedText("torrServerImageDescription"),
                ) {
                    OutlinedTextField(
                        value = draft.image,
                        onValueChange = { draft = draft.copy(image = it.trim()) },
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
                    value = draft.port,
                    onValueChange = { draft = draft.copy(port = it.filter(Char::isDigit).take(5)) },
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

        SettingsSection(title = localizedText("torrServerCache")) {
            SettingsItem(
                title = localizedText("torrServerCachePerTorrent"),
                description = localizedText("torrServerCachePerTorrentDescription"),
            ) {
                NumberField(
                    value = draft.cachePerTorrent,
                    onValueChange = { draft = draft.copy(cachePerTorrent = it) },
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
                    value = draft.cacheGlobal,
                    onValueChange = { draft = draft.copy(cacheGlobal = it) },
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
                    value = draft.lifetime,
                    onValueChange = { draft = draft.copy(lifetime = it.filter(Char::isDigit).take(2)) },
                    suffix = localizedText("torrServerSecondShort"),
                    isError = !parsed.lifetimeValid,
                )
            }
            SettingsDivider()
            SettingsItem(
                title = localizedText("torrServerDeleteOlderThan"),
                description = localizedText("torrServerDeleteOlderThanDescription"),
            ) {
                NumberField(
                    value = draft.deleteOlderThanDays,
                    onValueChange = { draft = draft.copy(deleteOlderThanDays = it.filter(Char::isDigit).take(3)) },
                    suffix = localizedText("torrServerDayShort"),
                    isError = !parsed.deleteOlderThanValid,
                )
            }
        }

        SettingsSection(title = localizedText("torrServerSeeding")) {
            SettingsItem(
                title = localizedText("torrServerSeeding"),
                description = localizedText("torrServerSeedingDescription"),
            ) {
                Switch(
                    checked = draft.seeding,
                    onCheckedChange = { value ->
                        if (value) {
                            draft = draft.copy(seeding = true)
                            persist(saved.copy(seedingEnabled = true))
                            applyLive()
                        } else {
                            warningOpen = true
                        }
                    },
                )
            }
        }

        SettingsSection(title = localizedText("torrServerPaths")) {
            SettingsItem(
                title = localizedText("torrServerCachePath"),
                description = localizedText("torrServerCachePathDescription"),
            ) {
                PathField(
                    value = draft.cachePath,
                    onValueChange = { draft = draft.copy(cachePath = it) },
                    isError = !parsed.cachePathValid,
                    resolve = configurationService.paths::resolve,
                )
            }
            SettingsDivider()
            SettingsItem(
                title = localizedText("torrServerConfigPath"),
                description = localizedText("torrServerConfigPathDescription"),
            ) {
                PathField(
                    value = draft.configPath,
                    onValueChange = { draft = draft.copy(configPath = it) },
                    isError = !parsed.configPathValid,
                    resolve = configurationService.paths::resolve,
                )
            }
        }

        SettingsSection(title = localizedText("torrServerApply")) {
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
            Row(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    enabled = pending != null && !applying,
                    onClick = {
                        val next = pending ?: return@Button
                        persist(next)
                        applying = true
                        scope.launch {
                            try {
                                if (torrServerRequiresContainerRecreate(saved, next)) {
                                    when (val result = service.restartContainer()) {
                                        is TorrServerState.Failed -> {
                                            messageKey = result.messageKey
                                            messageDetail = result.detail
                                        }

                                        is TorrServerState.Running -> {
                                            messageKey = "torrServerApplied"
                                            messageDetail = null
                                        }

                                        else -> {
                                            messageKey = null
                                            messageDetail = null
                                        }
                                    }
                                } else {
                                    service.applyLiveSettings()
                                        .onSuccess {
                                            messageKey = "torrServerLiveApplied"
                                            messageDetail = null
                                        }
                                        .onFailure {
                                            messageKey = "torrServerApplyFailed"
                                            messageDetail = it.message
                                        }
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                messageKey = "torrServerApplyFailed"
                                messageDetail = e.message
                            } finally {
                                applying = false
                            }
                        }
                    },
                ) {
                    Text(
                        localizedText(
                            if (pendingContainer != null) "torrServerApply" else "torrServerApplyLive",
                        ),
                    )
                }
                if (applying) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            }
            if (pendingContainer != null && pendingLive != null) {
                // Both groups changed: recreating the container applies the live fields too.
                Text(
                    text = localizedText("torrServerApplyBothHint"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Box(Modifier.padding(top = 10.dp)) { TorrServerStatusRow(state) }
            messageKey?.let { key ->
                Text(
                    text = localizedText(key) +
                        (messageDetail?.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }

    if (warningOpen) {
        AlertDialog(
            onDismissRequest = { warningOpen = false },
            title = { Text(localizedText("torrServerSeedingWarningTitle")) },
            text = { Text(localizedText("torrServerSeedingWarning")) },
            confirmButton = {
                TextButton(onClick = {
                    warningOpen = false
                    draft = draft.copy(seeding = false)
                    persist(saved.copy(seedingEnabled = false))
                    applyLive()
                }) { Text(localizedText("torrServerSeedingWarningDisable")) }
            },
            dismissButton = {
                TextButton(onClick = { warningOpen = false }) {
                    Text(localizedText("torrServerSeedingWarningKeep"))
                }
            },
        )
    }
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    suffix: String,
    isError: Boolean,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(8)) },
        singleLine = true,
        enabled = enabled,
        isError = isError,
        suffix = { Text(suffix) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PathField(
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    resolve: (String) -> String,
) {
    Column {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            isError = isError,
            supportingText = if (isError) {
                { Text(localizedText("torrServerPathInvalid")) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (!isError) {
            Text(
                text = resolve(value),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
