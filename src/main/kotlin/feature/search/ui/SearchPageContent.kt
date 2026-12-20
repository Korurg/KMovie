package com.github.korurg.feature.search.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.search.domain.SearchQueryRules
import com.github.korurg.feature.search.domain.SearchSource
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.TmdbBadgeBackground
import com.github.korurg.ui.theme.TmdbBadgeForeground

/** Stateless layout of the search screen. */
@Composable
internal fun SearchPageContent(state: SearchUiState, callbacks: SearchPageCallbacks) {
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        SearchHeader(state, callbacks)
        Spacer(Modifier.height(12.dp))
        if (state.tmdbAvailable && state.source == SearchSource.TMDB) {
            SuggestionResults(state, callbacks)
        } else {
            SearchFilterRows(state, callbacks)
            Spacer(Modifier.height(12.dp))
            SearchStatusRows(state, callbacks)
            Spacer(Modifier.height(8.dp))
            ResultsList(state, callbacks)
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
private fun SearchHeader(state: SearchUiState, callbacks: SearchPageCallbacks) {
    Column {
        Text(localizedText("search"), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(10.dp))
        if (state.tmdbAvailable) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SourceChip(
                    label = "TMDB",
                    selected = state.source == SearchSource.TMDB,
                    onClick = { callbacks.onSourceSelected(SearchSource.TMDB) },
                )
                SourceChip(
                    label = localizedText("searchSourceJackett"),
                    selected = state.source == SearchSource.JACKETT,
                    onClick = { callbacks.onSourceSelected(SearchSource.JACKETT) },
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SearchField(
                value = state.query,
                onValueChange = callbacks.onQueryChanged,
                onClear = callbacks.onQueryCleared,
                showTmdbMark = state.tmdbAvailable && state.source == SearchSource.TMDB,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            SearchFieldActions(state, callbacks)
        }
    }
}

@Composable
private fun SearchFieldActions(state: SearchUiState, callbacks: SearchPageCallbacks) {
    if (state.tmdbAvailable && state.source == SearchSource.TMDB) {
        if (state.tmdbSearching) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp)
            Spacer(Modifier.width(8.dp))
        }
    } else {
        IconButton(
            enabled = state.query.trim().length >= SearchQueryRules.MIN_QUERY_LENGTH && !state.loading,
            onClick = callbacks.onRefresh,
        ) {
            Icon(Icons.Default.Refresh, contentDescription = localizedText("refreshSearch"))
        }
        if (state.hasFilters) {
            TextButton(onClick = callbacks.onResetFilters) {
                Icon(
                    Icons.Default.FilterAltOff,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(localizedText("resetFilters"))
            }
        }
    }
}

@Composable
private fun SourceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}

/** Suggestion list of the TMDB source. */
@Composable
private fun ColumnScope.SuggestionResults(state: SearchUiState, callbacks: SearchPageCallbacks) {
    state.tmdbSearchError?.let {
        Text(localizedText(it), color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(8.dp))
    }
    if (state.query.trim().length < SearchQueryRules.MIN_QUERY_LENGTH) {
        Text(
            text = localizedText("tmdbSearchHint"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    if (state.isEmptySuggestionResult()) {
        Text(localizedText("nothingFound"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val listState = rememberLazyListState()
    Row(
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.widthIn(max = 620.dp).fillMaxHeight(),
        ) {
            itemsIndexed(state.suggestions, key = { _, suggestion -> suggestion.key }) { index, suggestion ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
                SearchSuggestionRow(
                    suggestion = suggestion,
                    onOpen = { callbacks.onOpenSuggestion(suggestion) },
                    onHover = { callbacks.onSuggestionHovered(suggestion) },
                )
            }
        }
        Column(Modifier.weight(1f)) {
            state.previewedSuggestion?.let { previewed ->
                SearchSuggestionPreview(
                    suggestion = previewed,
                    onOpen = { callbacks.onOpenSuggestion(previewed) },
                    modifier = Modifier.fillMaxWidth(),
                )
            } ?: SearchSuggestionPreviewHint(Modifier.fillMaxWidth())
        }
    }
    Text(
        text = localizedText("tmdbSuggestionHint"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

private fun SearchUiState.isEmptySuggestionResult(): Boolean {
    if (tmdbSearching || tmdbSearchError != null) return false
    if (suggestions.isNotEmpty()) return false
    return tmdbAppliedQuery == query.trim()
}

@Composable
private fun SearchFilterRows(state: SearchUiState, callbacks: SearchPageCallbacks) {
    FilterRow(label = localizedText("filterCategory")) {
        CategoryChips(
            categories = state.response.categories.map { it.value },
            selected = state.category,
            onSelect = callbacks.onCategorySelected,
        )
    }
    Spacer(Modifier.height(8.dp))
    FilterRow(label = localizedText("filterAudio")) {
        VoiceChips(
            voices = state.response.voices.map { it.value },
            available = state.response.voices.filter { it.available }.map { it.value },
            selected = state.voice,
            onSelect = callbacks.onVoiceSelected,
        )
    }
    Spacer(Modifier.height(8.dp))
    FilterRow(label = localizedText("filterQuality")) {
        QualityChips(
            selected = state.quality,
            available = state.response.qualities.filter { it.available }.map { it.value }.toSet(),
            onSelect = callbacks.onQualitySelected,
        )
    }
    Spacer(Modifier.height(8.dp))
    FilterRow(label = localizedText("filterSeasons")) {
        SeasonChips(
            seasons = state.response.seasons.map { it.value },
            available = state.response.seasons.filter { it.available }.map { it.value }.toSet(),
            selected = state.season,
            onSelect = callbacks.onSeasonSelected,
        )
    }
    Spacer(Modifier.height(8.dp))
    FilterRow(label = localizedText("filterSort")) {
        SortChips(
            selected = state.sort,
            descending = state.descending,
            onSortSelect = callbacks.onSortSelected,
        )
    }
}

@Composable
private fun SearchStatusRows(state: SearchUiState, callbacks: SearchPageCallbacks) {
    if (state.loading) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                localizedText("searching"),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium,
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

@Composable
private fun ColumnScope.ResultsList(state: SearchUiState, callbacks: SearchPageCallbacks) {
    val listState = rememberLazyListState()
    Box(Modifier.fillMaxWidth().weight(1f)) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(state.response.items, key = { it.key }) { result ->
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
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(listState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    showTmdbMark: Boolean = false,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(localizedText("searchPlaceholder")) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showTmdbMark) {
                    Surface(
                        color = TmdbBadgeBackground,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = "TMDB",
                            style = MaterialTheme.typography.labelSmall,
                            color = TmdbBadgeForeground,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                if (value.isNotEmpty()) {
                    IconButton(onClick = onClear) {
                        Icon(Icons.Default.Close, contentDescription = localizedText("clear"))
                    }
                }
            }
        },
        modifier = modifier,
    )
}
