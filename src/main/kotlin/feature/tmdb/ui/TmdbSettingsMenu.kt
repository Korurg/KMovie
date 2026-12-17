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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.configuration.model.TmdbConfig
import com.github.korurg.feature.settings.ui.SettingsDivider
import com.github.korurg.feature.settings.ui.SettingsItem
import com.github.korurg.feature.settings.ui.SettingsPage
import com.github.korurg.feature.settings.ui.SettingsSection
import com.github.korurg.feature.tmdb.TmdbGenreLoader
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.domain.TmdbStatus
import com.github.korurg.feature.tmdb.posters.TmdbPosterCache
import com.github.korurg.ui.formatSize
import com.github.korurg.ui.localizedText
import org.koin.compose.koinInject

/**
 * TMDB settings: the key, the connection check and the poster cache budget.
 *
 * The connection check exists because TMDB is blocked or unreliable on some networks;
 * a user needs to know that "no results" is the network, not their query.
 */
@Composable
fun TmdbSettingsMenu(
    configurationService: ConfigurationService = koinInject(),
    service: TmdbService = koinInject(),
    cache: TmdbPosterCache = koinInject(),
    genreLoader: TmdbGenreLoader = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val state = remember(configurationService, service, cache, genreLoader, scope) {
        TmdbSettingsState(configurationService, service, cache, genreLoader, scope)
    }
    LaunchedEffect(Unit) {
        state.loadInitial()
    }
    SettingsPage(
        title = localizedText("tmdbSettings"),
        description = localizedText("tmdbSettingsDescription"),
    ) {
        ConnectionSection(state)
        GenresSection(state)
        PosterCacheSection(state)
    }
}

@Composable
private fun ConnectionSection(state: TmdbSettingsState) {
    SettingsSection(title = localizedText("tmdbConnection")) {
        TmdbEnabledField(state)
        SettingsDivider()
        TmdbApiKeyField(state)
        SettingsDivider()
        TmdbCheckField(state)
    }
}

@Composable
private fun TmdbEnabledField(state: TmdbSettingsState) {
    SettingsItem(
        title = localizedText("tmdbEnabled"),
        description = localizedText("tmdbEnabledDescription"),
    ) {
        Switch(checked = state.enabled, onCheckedChange = state::updateEnabled)
    }
}

@Composable
private fun TmdbApiKeyField(state: TmdbSettingsState) {
    SettingsItem(
        title = localizedText("tmdbApiKey"),
        description = localizedText("tmdbApiKeyDescription"),
    ) {
        OutlinedTextField(
            value = state.apiKey,
            onValueChange = state::updateApiKey,
            visualTransformation = PasswordVisualTransformation(),
            placeholder = { Text("••••••••••••••••") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TmdbCheckField(state: TmdbSettingsState) {
    SettingsItem(
        title = localizedText("tmdbCheck"),
        description = localizedText("tmdbCheckDescription"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(onClick = state::check, enabled = !state.checking && state.apiKey.isNotBlank()) {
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
private fun GenresSection(state: TmdbSettingsState) {
    SettingsSection(title = localizedText("tmdbGenres")) {
        SettingsItem(
            title = localizedText("tmdbGenresTitle"),
            description = localizedText("tmdbGenresDescription"),
        ) {
            val loaded = remember(state.genreRefresh, state.loading) {
                state.loadedLanguages()
            }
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
                onClick = state::reloadGenres,
                enabled = !state.loading && state.apiKey.isNotBlank(),
            ) {
                Text(localizedText("tmdbGenresReload"))
            }
        }
    }
}

@Composable
private fun PosterCacheSection(state: TmdbSettingsState) {
    SettingsSection(title = localizedText("tmdbPosterCache")) {
        SettingsItem(
            title = localizedText("tmdbPosterCacheLimit"),
            description = localizedText("tmdbPosterCacheLimitDescription"),
        ) {
            OutlinedTextField(
                value = state.cacheLimit,
                onValueChange = state::updateCacheLimit,
                singleLine = true,
                isError = !state.limitValid,
                suffix = { Text(localizedText("tmdbMib")) },
                supportingText = if (!state.limitValid) {
                    {
                        Text(
                            localizedText(
                                "tmdbPosterCacheLimitInvalid",
                                "min" to formatSize(TmdbConfig.MIN_POSTER_CACHE_LIMIT_BYTES),
                                "max" to formatSize(TmdbConfig.MAX_POSTER_CACHE_LIMIT_BYTES),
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
            TextButton(onClick = state::clearCache) {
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
