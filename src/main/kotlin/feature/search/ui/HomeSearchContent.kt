package com.github.korurg.feature.search.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.search.domain.SearchQueryRules
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.TmdbBadgeBackground
import com.github.korurg.ui.theme.TmdbBadgeForeground

/** Stateless home search block: the strip plus results of the available source. */
@Composable
internal fun HomeSearchContent(state: SearchUiState, callbacks: HomeSearchCallbacks) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HomeSearchField(
            state = state,
            onValueChange = callbacks.onQueryChanged,
            onClear = callbacks.onQueryCleared,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.tmdbAvailable) {
            TmdbHomeResults(state, callbacks)
        } else {
            JackettHomeResults(state, callbacks)
        }
    }
    state.audioPicker?.let { picker ->
        SearchAudioPickerDialog(
            state = picker,
            onPick = callbacks.onAudioOptionPicked,
            onDismiss = callbacks.onAudioPickerDismissed,
            onRatingChange = callbacks.onAudioOptionRated,
        )
    }
}

@Composable
private fun HomeSearchField(
    state: SearchUiState,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = state.query,
        onValueChange = onValueChange,
        placeholder = { Text(localizedText("homeSearchPlaceholder")) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.tmdbAvailable && state.tmdbSearching) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                }
                SourceBadge(tmdb = state.tmdbAvailable)
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = onClear) {
                        Icon(Icons.Default.Close, contentDescription = localizedText("clear"))
                    }
                }
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun SourceBadge(tmdb: Boolean) {
    val background = if (tmdb) TmdbBadgeBackground else MaterialTheme.colorScheme.surfaceVariant
    val foreground = if (tmdb) TmdbBadgeForeground else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(color = background, shape = MaterialTheme.shapes.small) {
        Text(
            text = if (tmdb) "TMDB" else "JACKETT",
            style = MaterialTheme.typography.labelSmall,
            color = foreground,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun TmdbHomeResults(state: SearchUiState, callbacks: HomeSearchCallbacks) {
    val query = state.query.trim()
    state.tmdbSearchError?.let { error ->
        Text(localizedText(error), color = MaterialTheme.colorScheme.error)
    }
    if (query.length < SearchQueryRules.MIN_QUERY_LENGTH) {
        if (state.query.isNotEmpty()) {
            Text(
                text = localizedText("tmdbSearchHint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    if (state.suggestions.isNotEmpty()) {
        SearchSuggestionPosterGrid(
            query = state.query,
            suggestions = state.suggestions,
            onOpen = callbacks.onOpenSuggestion,
        )
        return
    }
    if (!state.tmdbSearching && state.tmdbSearchError == null && state.tmdbAppliedQuery == query) {
        Text(localizedText("nothingFound"), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun JackettHomeResults(state: SearchUiState, callbacks: HomeSearchCallbacks) {
    val query = state.query.trim()
    if (query.isNotEmpty() && query.length < SearchQueryRules.MIN_QUERY_LENGTH) {
        Text(
            text = localizedText("searchPlaceholder"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    if (query.length < SearchQueryRules.MIN_QUERY_LENGTH) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            JackettStatusRows(state, callbacks)
        }
        IconButton(
            enabled = !state.loading,
            onClick = callbacks.onRefresh,
        ) {
            Icon(Icons.Default.Refresh, contentDescription = localizedText("refreshSearch"))
        }
    }
    if (state.searched || state.loading) {
        SearchFilterBar(state = state, callbacks = callbacks)
    }
    if (state.response.items.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.response.items.forEach { result ->
                key(result.key) {
                    SearchResultItem(
                        result = result,
                        state = SearchResultItemUiState(
                            adding = result.torrentLink?.let { state.adding.contains(it) } == true,
                            evaluation = state.evaluations[result.key],
                            isBest = result.key == state.bestKey,
                        ),
                        onClick = { callbacks.onOpenResult(result) },
                        onWatch = { callbacks.onWatch(result) },
                    )
                }
            }
        }
    }
}

@Composable
private fun JackettStatusRows(state: SearchUiState, callbacks: HomeSearchCallbacks) {
    if (state.loading) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp)
            Text(
                text = localizedText("searching"),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
    state.error?.let { Text(localizedText(it), color = MaterialTheme.colorScheme.error) }
    state.notice?.let { key ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = localizedText(key),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = callbacks.onNoticeDismissed) { Text(localizedText("close")) }
        }
    }
    if (state.response.failedIndexers.isNotEmpty()) {
        val unknownIndexer = localizedText("unknownIndexer")
        val names = state.response.failedIndexers.joinToString { it.ifBlank { unknownIndexer } }
        Text(
            text = "${localizedText("indexersFailed")}: $names",
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
    if (state.searched && state.response.items.isEmpty()) {
        val key = if (state.response.failedIndexers.isNotEmpty() && state.response.totalResults == 0) {
            "noResultsIndexerFailure"
        } else {
            "nothingFound"
        }
        Text(localizedText(key))
    }
}
