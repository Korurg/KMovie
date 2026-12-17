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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.github.korurg.feature.tmdb.posters.PosterCacheStats
import com.github.korurg.feature.tmdb.posters.TmdbPosterCache
import com.github.korurg.ui.formatSize
import com.github.korurg.ui.localizedText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import java.util.Locale

private const val MIB = 1024.0 * 1024.0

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
    val saved = configurationService.appConfig.tmdbConfig
    var enabled by remember { mutableStateOf(saved.enabled) }
    var apiKey by remember { mutableStateOf(saved.apiKey) }
    var cacheLimit by remember { mutableStateOf(formatMib(saved.posterCacheLimitBytes)) }
    var status by remember { mutableStateOf<TmdbStatus>(TmdbStatus.Unknown) }
    var checking by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var stats by remember { mutableStateOf<PosterCacheStats?>(null) }
    var messageKey by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    // Bumped after a genre reload so the "loaded languages" line re-reads the DB.
    var genreRefresh by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        stats = withContext(Dispatchers.IO) { cache.stats() }
        if (saved.configured) status = service.status.value
    }

    fun persist(next: TmdbConfig) {
        configurationService.save(appConfig = configurationService.appConfig.copy(tmdbConfig = next))
    }

    /** Current stored section: the local `saved` snapshot goes stale after each save. */
    fun current(): TmdbConfig = configurationService.appConfig.tmdbConfig

    /** Keeps the saved limit in step with the field while it stays valid. */
    fun persistLimit() {
        val bytes = parseMib(cacheLimit) ?: return
        if (bytes in TmdbConfig.MIN_POSTER_CACHE_LIMIT_BYTES..TmdbConfig.MAX_POSTER_CACHE_LIMIT_BYTES) {
            persist(current().copy(posterCacheLimitBytes = bytes))
        }
    }

    val limitBytes = parseMib(cacheLimit)
    val limitValid = limitBytes != null &&
        limitBytes in TmdbConfig.MIN_POSTER_CACHE_LIMIT_BYTES..TmdbConfig.MAX_POSTER_CACHE_LIMIT_BYTES

    fun check() {
        scope.launch {
            checking = true
            messageKey = null
            // The key might have been typed a moment ago; the save is immediate, so
            // the check reads what is stored now.
            status = service.checkConnection()
            checking = false
            // A working integration loads the genre catalog right away, so the
            // search screen can name genres without waiting for a restart.
            if (status == TmdbStatus.Ok) {
                val loaded = genreLoader.refresh()
                messageKey = if (loaded) null else "tmdbGenresFailed"
                messageIsError = !loaded
            }
        }
    }

    SettingsPage(
        title = localizedText("tmdbSettings"),
        description = localizedText("tmdbSettingsDescription"),
    ) {
        SettingsSection(title = localizedText("tmdbConnection")) {
            SettingsItem(
                title = localizedText("tmdbEnabled"),
                description = localizedText("tmdbEnabledDescription"),
            ) {
                Switch(
                    checked = enabled,
                    onCheckedChange = { value ->
                        enabled = value
                        persist(current().copy(enabled = value))
                        if (value) check()
                    },
                )
            }
            SettingsDivider()
            SettingsItem(
                title = localizedText("tmdbApiKey"),
                description = localizedText("tmdbApiKeyDescription"),
            ) {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = {
                        apiKey = it.trim()
                        persist(current().copy(apiKey = apiKey))
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = { Text("••••••••••••••••") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            SettingsDivider()
            SettingsItem(
                title = localizedText("tmdbCheck"),
                description = localizedText("tmdbCheckDescription"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(onClick = { check() }, enabled = !checking && apiKey.isNotBlank()) {
                        if (checking) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(localizedText("tmdbCheckButton"))
                    }
                    StatusLabel(status)
                }
                messageKey?.let { key ->
                    Text(
                        text = localizedText(key),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (messageIsError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        SettingsSection(title = localizedText("tmdbGenres")) {
            SettingsItem(
                title = localizedText("tmdbGenresTitle"),
                description = localizedText("tmdbGenresDescription"),
            ) {
                val loaded = remember(genreRefresh, loading) { genreLoader.loadedLanguages() }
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
                    onClick = {
                        scope.launch {
                            loading = true
                            val ok = genreLoader.refresh(force = true)
                            messageKey = if (ok) null else "tmdbGenresFailed"
                            messageIsError = !ok
                            loading = false
                            // The count comes from the database and changed just now.
                            genreRefresh++
                        }
                    },
                    enabled = !loading && apiKey.isNotBlank(),
                ) {
                    Text(localizedText("tmdbGenresReload"))
                }
            }
        }

        SettingsSection(title = localizedText("tmdbPosterCache")) {
            SettingsItem(
                title = localizedText("tmdbPosterCacheLimit"),
                description = localizedText("tmdbPosterCacheLimitDescription"),
            ) {
                OutlinedTextField(
                    value = cacheLimit,
                    onValueChange = {
                        cacheLimit = it.filter(Char::isDigit).take(6)
                        persistLimit()
                    },
                    singleLine = true,
                    isError = !limitValid,
                    suffix = { Text(localizedText("tmdbMib")) },
                    supportingText = if (!limitValid) {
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
                stats?.let { current ->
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
                TextButton(
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { stats = cache.clear() }
                            messageKey = "tmdbPosterCacheCleared"
                            messageIsError = false
                        }
                    },
                ) {
                    Text(localizedText("tmdbPosterCacheClear"))
                }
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

private fun formatMib(bytes: Long): String = String.format(Locale.ROOT, "%.0f", bytes / MIB)

private fun parseMib(text: String): Long? =
    text.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { (it * MIB).toLong() }
