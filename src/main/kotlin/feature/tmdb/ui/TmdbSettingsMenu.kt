package com.github.korurg.feature.tmdb.ui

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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.tmdb.domain.TmdbPosterCacheLimits
import com.github.korurg.feature.tmdb.domain.TmdbStatus
import com.github.korurg.shared.format.formatSize
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.settings.SettingsDivider
import com.github.korurg.ui.widgets.settings.SettingsItem
import com.github.korurg.ui.widgets.settings.SettingsPage
import com.github.korurg.ui.widgets.settings.SettingsSection
import org.koin.compose.koinInject

/**
 * TMDB settings: the key, the connection check and the poster cache budget.
 *
 * The connection check exists because TMDB is blocked or unreliable on some networks;
 * a user needs to know that "no results" is the network, not their query.
 */
@Composable
fun TmdbSettingsMenu() {
    val stateHolder: TmdbSettingsStateHolder = koinInject()
    val state by stateHolder.state.collectAsState()
    LaunchedEffect(Unit) {
        stateHolder.onScreenEntered()
    }
    SettingsPage(
        title = localizedText("tmdbSettings"),
        description = localizedText("tmdbSettingsDescription"),
    ) {
        ConnectionSection(
            state = state,
            onEnabledChange = stateHolder::onEnabledChanged,
            onApiKeyChange = stateHolder::onApiKeyChanged,
            onCheck = stateHolder::onCheckConnection,
        )
        GenresSection(state = state, onReload = stateHolder::onReloadGenres)
        PosterCacheSection(
            state = state,
            onLimitChange = stateHolder::onCacheLimitChanged,
            onClear = stateHolder::onClearCache,
        )
    }
}

@Composable
private fun ConnectionSection(
    state: TmdbSettingsUiState,
    onEnabledChange: (Boolean) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onCheck: () -> Unit,
) {
    SettingsSection(title = localizedText("tmdbConnection")) {
        TmdbEnabledField(enabled = state.enabled, onEnabledChange = onEnabledChange)
        SettingsDivider()
        TmdbApiKeyField(apiKey = state.apiKey, onApiKeyChange = onApiKeyChange)
        SettingsDivider()
        TmdbCheckField(state = state, onCheck = onCheck)
    }
}

@Composable
private fun TmdbEnabledField(enabled: Boolean, onEnabledChange: (Boolean) -> Unit) {
    SettingsItem(
        title = localizedText("tmdbEnabled"),
        description = localizedText("tmdbEnabledDescription"),
    ) {
        Switch(checked = enabled, onCheckedChange = onEnabledChange)
    }
}

@Composable
private fun TmdbApiKeyField(apiKey: String, onApiKeyChange: (String) -> Unit) {
    SettingsItem(
        title = localizedText("tmdbApiKey"),
        description = localizedText("tmdbApiKeyDescription"),
    ) {
        OutlinedTextField(
            value = apiKey,
            onValueChange = onApiKeyChange,
            visualTransformation = PasswordVisualTransformation(),
            placeholder = { Text("••••••••••••••••") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TmdbCheckField(state: TmdbSettingsUiState, onCheck: () -> Unit) {
    SettingsItem(
        title = localizedText("tmdbCheck"),
        description = localizedText("tmdbCheckDescription"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(onClick = onCheck, enabled = !state.checking && state.apiKey.isNotBlank()) {
                if (state.checking) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(localizedText("tmdbCheckButton"))
            }
            StatusLabel(state.status)
        }
        state.messageKey?.let { key ->
            Text(
                text = localizedText(key),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.messageIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun GenresSection(state: TmdbSettingsUiState, onReload: () -> Unit) {
    SettingsSection(title = localizedText("tmdbGenres")) {
        SettingsItem(
            title = localizedText("tmdbGenresTitle"),
            description = localizedText("tmdbGenresDescription"),
        ) {
            val loaded = state.loadedLanguages
            Text(
                text = if (loaded.isEmpty()) {
                    localizedText("tmdbGenresNotLoaded")
                } else {
                    localizedText("tmdbGenresLoaded", "langs" to loaded.joinToString(", "))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = onReload,
                enabled = !state.loading && state.apiKey.isNotBlank(),
            ) {
                Text(localizedText("tmdbGenresReload"))
            }
        }
    }
}

@Composable
private fun PosterCacheSection(state: TmdbSettingsUiState, onLimitChange: (String) -> Unit, onClear: () -> Unit) {
    SettingsSection(title = localizedText("tmdbPosterCache")) {
        SettingsItem(
            title = localizedText("tmdbPosterCacheLimit"),
            description = localizedText("tmdbPosterCacheLimitDescription"),
        ) {
            OutlinedTextField(
                value = state.cacheLimit,
                onValueChange = onLimitChange,
                singleLine = true,
                isError = !state.limitValid,
                suffix = { Text(localizedText("tmdbMib")) },
                supportingText = if (!state.limitValid) {
                    {
                        Text(
                            localizedText(
                                "tmdbPosterCacheLimitInvalid",
                                "min" to formatSize(TmdbPosterCacheLimits.MIN_BYTES),
                                "max" to formatSize(TmdbPosterCacheLimits.MAX_BYTES),
                            ),
                        )
                    }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
            )
            state.stats?.let { current ->
                Text(
                    text = localizedText(
                        "tmdbPosterCacheUsage",
                        "files" to current.files,
                        "used" to formatSize(current.bytes),
                        "limit" to formatSize(current.limitBytes),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            TextButton(onClick = onClear) {
                Text(localizedText("tmdbPosterCacheClear"))
            }
        }
    }
}

@Composable
private fun StatusLabel(status: TmdbStatus) {
    when (status) {
        TmdbStatus.Unknown -> Text(
            text = localizedText("tmdbStatusUnknown"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        TmdbStatus.Checking -> Text(
            text = localizedText("tmdbStatusChecking"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        TmdbStatus.Ok -> Text(
            text = localizedText("tmdbStatusOk"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )

        is TmdbStatus.Unauthorized -> Text(
            text = localizedText("tmdbStatusUnauthorized"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )

        is TmdbStatus.Unreachable -> Column {
            Text(
                text = localizedText("tmdbStatusBlocked"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            status.detail?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
