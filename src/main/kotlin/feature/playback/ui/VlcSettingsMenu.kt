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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.playback.VlcLocator
import com.github.korurg.feature.settings.ui.SettingsDivider
import com.github.korurg.feature.settings.ui.SettingsItem
import com.github.korurg.feature.settings.ui.SettingsPage
import com.github.korurg.feature.settings.ui.SettingsSection
import com.github.korurg.ui.localizedText
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Path to the VLC executable.
 *
 * Detection is an explicit button rather than an automatic probe on open: the user
 * should see, and be able to correct, what will actually be launched.
 */
@Composable
fun VlcSettingsMenu(
    configurationService: ConfigurationService = koinInject(),
    locator: VlcLocator = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val saved = configurationService.appConfig.vlcConfig.executablePath
    var path by remember { mutableStateOf(saved) }
    var detecting by remember { mutableStateOf(false) }
    var messageKey by remember { mutableStateOf<String?>(null) }
    var messageDetail by remember { mutableStateOf<String?>(null) }

    fun persist(value: String) {
        configurationService.save(
            appConfig = configurationService.appConfig.copy(
                vlcConfig = configurationService.appConfig.vlcConfig.copy(executablePath = value),
            ),
        )
    }

    SettingsPage(
        title = localizedText("vlcSettings"),
        description = localizedText("vlcSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("vlcPlayer")) {
            SettingsItem(
                title = localizedText("vlcPath"),
                description = localizedText("vlcPathDescription"),
            ) {
                OutlinedTextField(
                    value = path,
                    onValueChange = {
                        path = it
                        messageKey = null
                        messageDetail = null
                        persist(it)
                    },
                    placeholder = { Text("/usr/bin/vlc") },
                    singleLine = true,
                    isError = messageKey == "vlcPathInvalid",
                    supportingText = if (messageKey == "vlcPathInvalid") {
                        { Text(localizedText("vlcPathInvalid")) }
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
                    Button(
                        onClick = {
                            scope.launch {
                                detecting = true
                                messageKey = null
                                messageDetail = null
                                val found = locator.detect()
                                detecting = false
                                if (found != null) {
                                    path = found
                                    persist(found)
                                    messageKey = "vlcPathDetected"
                                } else {
                                    messageKey = "vlcPathNotFound"
                                }
                            }
                        },
                        enabled = !detecting,
                    ) {
                        if (detecting) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Text(localizedText("vlcDetect"))
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    messageKey?.let { key ->
                        Column {
                            Text(
                                text = localizedText(key),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (key == "vlcPathDetected") {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                            )
                            messageDetail?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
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
