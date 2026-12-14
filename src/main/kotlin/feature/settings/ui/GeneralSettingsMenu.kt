package com.github.korurg.feature.settings.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.AppPaths
import com.github.korurg.shared.language.Language
import com.github.korurg.ui.localizedText
import org.koin.compose.koinInject

/**
 * General settings: the UI language and the data root.
 *
 * Only the root is editable; the caches and the database are stored relative to it
 * (`tmdb/posters`, `torrserver/cache`, `kmovie.db`), so one field moves them all. A new
 * root is stored immediately but takes effect on the next start, which the hint below
 * the field says.
 */
@Composable
fun GeneralSettingsMenu(
    language: Language,
    onLanguageChange: (Language) -> Unit,
    configurationService: ConfigurationService = koinInject(),
) {
    val saved = configurationService.appConfig.paths
    var root by remember { mutableStateOf(saved.root) }
    val trimmed = root.trim()
    val valid = AppPaths.isAbsolute(trimmed)
    val pending = valid && trimmed != saved.root

    SettingsPage(
        title = localizedText("generalSettings"),
        description = localizedText("generalSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("language")) {
            SettingsItem(
                title = localizedText("language"),
                description = localizedText("languageDescription"),
            ) {
                LanguageSelector(language, onLanguageChange)
            }
        }
        SettingsSection(title = localizedText("dataRoot")) {
            SettingsItem(
                title = localizedText("dataRoot"),
                description = localizedText("dataRootDescription"),
            ) {
                Column {
                    OutlinedTextField(
                        value = root,
                        onValueChange = { root = it },
                        singleLine = true,
                        isError = !valid,
                        supportingText = if (!valid) {
                            { Text(localizedText("torrServerPathInvalid")) }
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (valid) {
                        Text(
                            text = AppPaths(trimmed).rootPath().toString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (pending) {
                        Text(
                            text = localizedText("dataRootRestartRequired"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Button(
                        enabled = pending,
                        onClick = {
                            configurationService.save(
                                appConfig = configurationService.appConfig.copy(
                                    paths = configurationService.appConfig.paths.copy(root = trimmed),
                                ),
                            )
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Text(localizedText("apply"))
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageSelector(language: Language, onLanguageChange: (Language) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        OutlinedButton(onClick = { expanded = true }) {
            Text(localizedText(if (language == Language.RU) "languageRussian" else "languageEnglish"))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(localizedText("languageEnglish")) },
                onClick = {
                    expanded = false
                    onLanguageChange(Language.EN)
                },
            )
            DropdownMenuItem(
                text = { Text(localizedText("languageRussian")) },
                onClick = {
                    expanded = false
                    onLanguageChange(Language.RU)
                },
            )
        }
    }
}
