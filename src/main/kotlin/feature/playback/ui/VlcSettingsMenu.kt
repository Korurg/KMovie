package com.github.korurg.feature.playback.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.SettingsDivider
import com.github.korurg.ui.widgets.settings.SettingsItem
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection
import org.koin.compose.koinInject

/**
 * Path to the VLC executable.
 *
 * Detection is an explicit button rather than an automatic probe on open: the user
 * should see, and be able to correct, what will actually be launched.
 */
@Composable
fun VlcSettingsMenu() {
    val holder: VlcSettingsStateHolder = koinInject()
    val state by holder.state.collectAsState()

    SettingsPage(
        title = localizedText("vlcSettings"),
        description = localizedText("vlcSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("vlcPlayer")) {
            SettingsItem(
                title = localizedText("vlcPath"),
                description = localizedText("vlcPathDescription"),
            ) {
                VlcPathEditor(
                    state = state,
                    onPathChange = holder::onPathChanged,
                    onDetect = holder::onDetect,
                )
            }
            SettingsDivider()
            SettingsItem(
                title = localizedText("vlcTracking"),
                description = localizedText("vlcTrackingDescription"),
            ) {
                Text(
                    text = localizedText("vlcTrackingHint"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun VlcPathEditor(state: VlcSettingsUiState, onPathChange: (String) -> Unit, onDetect: () -> Unit) {
    OutlinedTextField(
        value = state.path,
        onValueChange = onPathChange,
        placeholder = { Text("/usr/bin/vlc") },
        singleLine = true,
        isError = state.messageKey == MessageKey.VLC_PATH_INVALID,
        supportingText = if (state.messageKey == MessageKey.VLC_PATH_INVALID) {
            { Text(localizedText(MessageKey.VLC_PATH_INVALID)) }
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth(),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        VlcDetectButton(state.detecting, onDetect)
        Spacer(Modifier.width(4.dp))
        state.messageKey?.let { key -> VlcMessage(key, state.messageDetail) }
    }
}

@Composable
private fun VlcDetectButton(detecting: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !detecting) {
        if (detecting) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        } else {
            Text(localizedText("vlcDetect"))
        }
    }
}

@Composable
private fun VlcMessage(key: MessageKey, detail: String?) {
    Column {
        Text(
            text = localizedText(key),
            style = MaterialTheme.typography.bodySmall,
            color = if (key == MessageKey.VLC_PATH_DETECTED) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.error
            },
        )
        detail?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
