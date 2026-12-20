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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.settings.domain.LogLevelOption
import com.github.korurg.shared.language.Language
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.Choice
import com.github.korurg.ui.widgets.settings.SettingChoice
import com.github.korurg.ui.widgets.settings.SettingsItem
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection
import org.koin.compose.koinInject

/**
 * General settings: the UI language, the data root and the log level.
 *
 * Only the root is editable; the caches and the database are stored relative to it
 * (`tmdb/posters`, `torrserver/cache`, `kmovie.db`), so one field moves them all. A new
 * root is stored immediately but takes effect on the next start, which the hint below
 * the field says.
 */
@Composable
fun GeneralSettingsMenu() {
    val holder: GeneralSettingsStateHolder = koinInject()
    val state by holder.state.collectAsState()

    SettingsPage(
        title = localizedText("generalSettings"),
        description = localizedText("generalSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("language")) {
            SettingsItem(
                title = localizedText("language"),
                description = localizedText("languageDescription"),
            ) {
                LanguageSelector(state.language, holder::onLanguageChanged)
            }
        }
        SettingsSection(title = localizedText("dataRoot")) {
            SettingsItem(
                title = localizedText("dataRoot"),
                description = localizedText("dataRootDescription"),
            ) {
                DataRootEditor(
                    state = state,
                    onRootChange = holder::onRootChanged,
                    onApply = holder::onRootApplied,
                )
            }
        }
        LoggingSection(
            level = state.logLevel,
            onLevelChange = holder::onLogLevelSelected,
        )
    }
}

@Composable
private fun LoggingSection(level: LogLevelOption, onLevelChange: (LogLevelOption) -> Unit) {
    SettingsSection(title = localizedText("logging")) {
        SettingsItem(
            title = localizedText("logLevel"),
            description = localizedText("logLevelDescription"),
        ) {
            SettingChoice(
                options = LogLevelOption.entries.map { option ->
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

private fun logLevelTitleKey(level: LogLevelOption): String = when (level) {
    LogLevelOption.DEBUG -> "logLevelDebug"
    LogLevelOption.INFO -> "logLevelInfo"
    LogLevelOption.WARN -> "logLevelWarn"
    LogLevelOption.ERROR -> "logLevelError"
}

private fun logLevelDescriptionKey(level: LogLevelOption): String = when (level) {
    LogLevelOption.DEBUG -> "logLevelDebugDescription"
    LogLevelOption.INFO -> "logLevelInfoDescription"
    LogLevelOption.WARN -> "logLevelWarnDescription"
    LogLevelOption.ERROR -> "logLevelErrorDescription"
}

@Composable
private fun DataRootEditor(state: GeneralSettingsUiState, onRootChange: (String) -> Unit, onApply: () -> Unit) {
    Column {
        OutlinedTextField(
            value = state.root,
            onValueChange = onRootChange,
            singleLine = true,
            isError = !state.rootValid,
            supportingText = if (!state.rootValid) {
                { Text(localizedText("torrServerPathInvalid")) }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.rootValid) {
            Text(
                text = state.resolvedRoot,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (state.rootPending) {
            Text(
                text = localizedText("dataRootRestartRequired"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Button(
            enabled = state.rootPending,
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
