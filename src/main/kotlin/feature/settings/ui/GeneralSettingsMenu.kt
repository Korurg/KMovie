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
import com.github.korurg.configuration.model.LogLevel
import com.github.korurg.logging.LoggingService
import com.github.korurg.shared.language.Language
import com.github.korurg.ui.localizedText
import io.github.oshai.kotlinlogging.KotlinLogging
import org.koin.compose.koinInject

private val logger = KotlinLogging.logger {}

/**
 * General settings: the UI language, the data root and the log level.
 *
 * Only the root is editable; the caches and the database are stored relative to it
 * (`tmdb/posters`, `torrserver/cache`, `kmovie.db`), so one field moves them all. A new
 * root is stored immediately but takes effect on the next start, which the hint below
 * the field says.
 *
 * The log level is stored and applied immediately through [LoggingService].
 */
@Composable
fun GeneralSettingsMenu(
    language: Language,
    onLanguageChange: (Language) -> Unit,
    configurationService: ConfigurationService = koinInject(),
    loggingService: LoggingService = koinInject(),
) {
    val savedRoot = configurationService.appConfig.paths.root
    var root by remember { mutableStateOf(savedRoot) }
    var logLevel by remember { mutableStateOf(configurationService.appConfig.generalConfig.logLevel) }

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
                DataRootEditor(
                    root = root,
                    savedRoot = savedRoot,
                    onRootChange = { root = it },
                    onApply = {
                        configurationService.save(
                            appConfig = configurationService.appConfig.copy(
                                paths = configurationService.appConfig.paths.copy(root = root.trim()),
                            ),
                        )
                    },
                )
            }
        }
        LoggingSection(
            level = logLevel,
            onLevelChange = { level ->
                logLevel = level
                configurationService.save(
                    appConfig = configurationService.appConfig.copy(
                        generalConfig = configurationService.appConfig.generalConfig.copy(logLevel = level),
                    ),
                )
                loggingService.setLevel(level)
                logger.info { "logging: level changed to ${level.name}" }
            },
        )
    }
}

@Composable
private fun LoggingSection(level: LogLevel, onLevelChange: (LogLevel) -> Unit) {
    SettingsSection(title = localizedText("logging")) {
        SettingsItem(
            title = localizedText("logLevel"),
            description = localizedText("logLevelDescription"),
        ) {
            SettingChoice(
                options = LogLevel.entries.map { option ->
                    Choice(
                        value = option,
                        title = localizedText(logLevelTitleKey(option)),
                        description = localizedText(logLevelDescriptionKey(option)),
                    )
                },
                selected = level,
                onSelect = onLevelChange,
            )
        }
        Text(
            text = localizedText("logFilesHint"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

private fun logLevelTitleKey(level: LogLevel): String = when (level) {
    LogLevel.DEBUG -> "logLevelDebug"
    LogLevel.INFO -> "logLevelInfo"
    LogLevel.WARN -> "logLevelWarn"
    LogLevel.ERROR -> "logLevelError"
}

private fun logLevelDescriptionKey(level: LogLevel): String = when (level) {
    LogLevel.DEBUG -> "logLevelDebugDescription"
    LogLevel.INFO -> "logLevelInfoDescription"
    LogLevel.WARN -> "logLevelWarnDescription"
    LogLevel.ERROR -> "logLevelErrorDescription"
}

@Composable
private fun DataRootEditor(root: String, savedRoot: String, onRootChange: (String) -> Unit, onApply: () -> Unit) {
    val trimmed = root.trim()
    val valid = AppPaths.isAbsolute(trimmed)
    val pending = valid && trimmed != savedRoot
    Column {
        OutlinedTextField(
            value = root,
            onValueChange = onRootChange,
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
            onClick = onApply,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text(localizedText("apply"))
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
