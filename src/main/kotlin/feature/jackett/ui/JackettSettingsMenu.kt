package com.github.korurg.feature.jackett.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.JackettConfig
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.settings.ui.SettingsItem
import com.github.korurg.feature.settings.ui.SettingsPage
import com.github.korurg.feature.settings.ui.SettingsSection
import com.github.korurg.ui.localizedText
import org.koin.compose.koinInject

@Composable
fun JackettSettingsMenu(
    configurationService: ConfigurationService = koinInject(),
) {
    val config = configurationService.appConfig
    var jackettUrl by remember { mutableStateOf(config.jackettConfig.remoteJackettInstance?.url.orEmpty()) }
    var apiKey by remember { mutableStateOf(config.jackettConfig.remoteJackettInstance?.apiKey.orEmpty()) }

    /** Writes the edited instance as the single entry of the list. */
    fun saveInstance(url: String, key: String) {
        val current = configurationService.appConfig
        val instance = RemoteJackettInstance(url, key)
        configurationService.save(
            appConfig = current.copy(
                jackettConfig = JackettConfig(remoteJackettInstances = listOf(instance)),
            ),
        )
    }

    SettingsPage(
        title = localizedText("jackettSettings"),
        description = localizedText("jackettSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("jackettConnection")) {
            SettingsItem(
                title = localizedText("jackettUrl"),
                description = localizedText("jackettUrlDescription"),
            ) {
                OutlinedTextField(
                    value = jackettUrl,
                    onValueChange = { newUrl ->
                        jackettUrl = newUrl
                        saveInstance(newUrl, apiKey)
                    },
                    placeholder = { Text("http://localhost:9117") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            SettingsItem(
                title = localizedText("jackettApiKey"),
                description = localizedText("jackettApiKeyDescription"),
            ) {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { newKey ->
                        apiKey = newKey
                        saveInstance(jackettUrl, newKey)
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
