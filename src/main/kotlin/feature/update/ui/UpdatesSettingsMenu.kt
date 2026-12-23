package com.github.korurg.feature.update.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.update.domain.UpdatePhase
import com.github.korurg.shared.format.formatSize
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.SettingsDivider
import com.github.korurg.ui.widgets.settings.SettingsItem
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection
import org.koin.compose.koinInject

/** Updates settings: current version, manual check, installation and startup preference. */
@Composable
fun UpdatesSettingsMenu() {
    val stateHolder: UpdatesSettingsStateHolder = koinInject()
    val state by stateHolder.state.collectAsState()
    SettingsPage(
        title = localizedText("updatesSettings"),
        description = localizedText("updatesSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("updateApplication")) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(localizedText("updateCurrentVersion"), style = MaterialTheme.typography.bodyLarge)
                Text(state.currentVersion, style = MaterialTheme.typography.titleMedium)
            }
            SettingsDivider()
            UpdateControls(
                state = state,
                onCheck = stateHolder::onCheckForUpdates,
                onUpdate = stateHolder::onUpdate,
                onRetry = stateHolder::onRetry,
            )
        }
        SettingsSection(title = localizedText("updateStartup")) {
            SettingsItem(
                title = localizedText("updateCheckOnStartup"),
                description = localizedText("updateCheckOnStartupDescription"),
            ) {
                Switch(
                    checked = state.checkOnStartup,
                    onCheckedChange = stateHolder::onCheckOnStartupChanged,
                )
            }
        }
    }
}

@Composable
private fun UpdateControls(
    state: UpdatesSettingsUiState,
    onCheck: () -> Unit,
    onUpdate: () -> Unit,
    onRetry: () -> Unit,
) {
    val busy = state.phase == UpdatePhase.CHECKING ||
        state.phase == UpdatePhase.DOWNLOADING ||
        state.phase == UpdatePhase.RESTART_PENDING
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = onCheck, enabled = !busy) {
                if (state.phase == UpdatePhase.CHECKING) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(localizedText("updateCheckButton"))
            }
            if (state.phase == UpdatePhase.AVAILABLE) {
                Button(onClick = onUpdate) { Text(localizedText("updateButton")) }
            } else if (state.phase == UpdatePhase.RELEASE_FOUND) {
                Button(onClick = onUpdate) { Text(localizedText("updateDevDownloadButton")) }
            }
            if (state.canRetry) {
                Button(onClick = onRetry) { Text(localizedText("updateRetryButton")) }
            }
        }
        UpdateStatus(state)
    }
}

@Composable
private fun UpdateStatus(state: UpdatesSettingsUiState) {
    if (state.phase == UpdatePhase.DOWNLOADING) {
        DownloadStatus(state)
        return
    }
    if (state.phase == UpdatePhase.FAILED) {
        val key = state.errorMessageKey ?: return
        StatusText(localizedText(key), MaterialTheme.colorScheme.error)
        return
    }
    val text = updateStatusText(state) ?: return
    val color = when (state.phase) {
        UpdatePhase.CHECKING, UpdatePhase.RELEASE_FOUND -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.primary
    }
    StatusText(text, color)
}

@Composable
private fun updateStatusText(state: UpdatesSettingsUiState): String? {
    val version = state.latestVersion ?: state.currentVersion
    val downloadedPath = state.downloadedPath.orEmpty()
    return when (state.phase) {
        UpdatePhase.CHECKING -> localizedText("updateChecking")
        UpdatePhase.UP_TO_DATE -> localizedText("updateUpToDate", "version" to version)
        UpdatePhase.RELEASE_FOUND -> localizedText("updateDevReleaseFound", "version" to version)
        UpdatePhase.AVAILABLE -> localizedText("updateAvailable", "version" to version)
        UpdatePhase.RESTART_PENDING -> localizedText("updateRestartPending", "version" to version)
        UpdatePhase.DOWNLOADED -> localizedText("updateDownloaded", "version" to version, "path" to downloadedPath)
        UpdatePhase.IDLE, UpdatePhase.DOWNLOADING, UpdatePhase.FAILED -> null
    }
}

@Composable
private fun DownloadStatus(state: UpdatesSettingsUiState) {
    val progress = state.progress
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StatusText(
            localizedText("updateDownloading", "version" to (state.latestVersion ?: state.currentVersion)),
            MaterialTheme.colorScheme.onSurface,
        )
        if (progress == null || progress.totalBytes == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            return@Column
        }
        val fraction = progress.fraction
        if (fraction != null) {
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
        } else {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        StatusText(
            localizedText(
                "updateProgress",
                "downloaded" to formatSize(progress.downloadedBytes),
                "total" to formatSize(progress.totalBytes),
            ),
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatusText(text: String, color: Color) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = color)
}
