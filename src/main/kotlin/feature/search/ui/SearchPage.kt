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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.audio.ui.rememberAudioPicker
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.recommendation.domain.MonitorSize
import com.github.korurg.feature.title.ui.SearchSource
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.feature.title.ui.TmdbSuggestionPreview
import com.github.korurg.feature.title.ui.TmdbSuggestionPreviewHint
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.TmdbBadgeBackground
import com.github.korurg.ui.theme.TmdbBadgeForeground
import com.github.korurg.ui.widgets.TmdbSuggestionRow
import org.koin.compose.koinInject

/**
 * Search screen. All state lives in [SearchState], hoisted to the main window,
 * so switching to Settings and back keeps the query, filters, results and scroll.
 *
 * With a working TMDB integration the screen is a TMDB search by default: the field
 * suggests titles and picking one opens the title with its Jackett releases. The
 * source switch at the top falls back to the plain Jackett search for anything TMDB
 * does not know.
 */
@Composable
fun SearchPage(state: SearchState = koinInject(), monitorSize: MonitorSize? = null) {
    val scope = rememberCoroutineScope()
    val audioPicker = rememberAudioPicker()
    val services = rememberSearchPageServices()
    val tmdbAvailable = services.tmdbService.available
    val adding by services.addService.inProgress.collectAsState()

    // The three pipelines live in the controller; the page only hosts their effects.
    val controller = remember(services.service, services.tmdbService, services.recommender) {
        SearchController(
            state,
            services.tmdbState,
            services.service,
            services.tmdbService,
            recommender = services.recommender,
        )
    }
    SearchPageEffects(state, services, controller, monitorSize)

    val actions = remember(state, services.titlePage, services.watchRelease, scope, audioPicker) {
        SearchPageActions(state, services.titlePage, services.watchRelease, scope, audioPicker)
    }

    if (services.titlePage.target != null) {
        SearchTitleOverlay(services.titlePage, monitorSize)
        return
    }

    SearchPageContent(
        state = state,
        tmdb = services.tmdbState,
        tmdbAvailable = tmdbAvailable,
        adding = adding,
        actions = actions,
    )
    SearchAudioPicker(audioPicker, actions, state)
}

@Composable
private fun SearchPageContent(
    state: SearchState,
    tmdb: TmdbState,
    tmdbAvailable: Boolean,
    adding: Set<String>,
    actions: SearchPageActions,
) {
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        SearchHeader(state = state, tmdb = tmdb, tmdbAvailable = tmdbAvailable)
        Spacer(Modifier.height(12.dp))

        if (tmdbAvailable && tmdb.source == SearchSource.TMDB) {
            TmdbResults(
                state = state,
                tmdb = tmdb,
                onOpen = actions::openTitle,
            )
        } else {
            SearchFilterRows(state)
            Spacer(Modifier.height(12.dp))
            SearchStatusRows(state)
            Spacer(Modifier.height(8.dp))
            ResultsList(state, adding, onOpen = actions::openRelease, onWatch = actions::watch)
        }
    }
}

@Composable
private fun SearchHeader(state: SearchState, tmdb: TmdbState, tmdbAvailable: Boolean) {
    Column {
        Text(localizedText("search"), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(10.dp))
        if (tmdbAvailable) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SourceChip(
                    label = "TMDB",
                    selected = tmdb.source == SearchSource.TMDB,
                    onClick = {
                        tmdb.sourceChosen = true
                        tmdb.source = SearchSource.TMDB
                    },
                )
                SourceChip(
                    label = localizedText("searchSourceJackett"),
                    selected = tmdb.source == SearchSource.JACKETT,
                    onClick = {
                        tmdb.sourceChosen = true
                        tmdb.source = SearchSource.JACKETT
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SearchField(
                value = state.query,
                onValueChange = { state.query = it },
                onClear = {
                    state.query = ""
                    tmdb.suggestions = emptyList()
                    tmdb.appliedQuery = ""
                    tmdb.searchError = null
                },
                showTmdbMark = tmdbAvailable && tmdb.source == SearchSource.TMDB,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            SearchFieldActions(state, tmdb, tmdbAvailable)
        }
    }
}

@Composable
private fun SearchFieldActions(state: SearchState, tmdb: TmdbState, tmdbAvailable: Boolean) {
    if (tmdbAvailable && tmdb.source == SearchSource.TMDB) {
        if (tmdb.searching) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp)
            Spacer(Modifier.width(8.dp))
        }
    } else {
        IconButton(
            enabled = state.query.trim().length >= MIN_QUERY_LENGTH && !state.loading,
            onClick = { state.refreshGeneration++ },
        ) {
            Icon(Icons.Default.Refresh, contentDescription = localizedText("refreshSearch"))
        }
        if (state.hasFilters) {
            TextButton(onClick = { state.resetFilters() }) {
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
private fun ColumnScope.TmdbResults(state: SearchState, tmdb: TmdbState, onOpen: (TmdbTitle) -> Unit) {
    tmdb.searchError?.let {
        Text(localizedText(it), color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(8.dp))
    }
    if (state.query.trim().length < MIN_QUERY_LENGTH) {
        Text(
            text = localizedText("tmdbSearchHint"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    if (tmdb.isEmptyResult(state.query)) {
        Text(localizedText("nothingFound"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    // Narrow list on the left, details on the right: the rows are short, and the
    // right half of a wide window would otherwise stay empty. The panel previews the
    // title under the cursor, so a click is not a leap into the unknown.
    Row(
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        LazyColumn(
            state = tmdb.suggestionsListState,
            modifier = Modifier.widthIn(max = 620.dp).fillMaxHeight(),
        ) {
            itemsIndexed(tmdb.suggestions, key = { _, title -> title.key }) { index, title ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
                TmdbSuggestionRow(
                    title = title,
                    onOpen = { onOpen(title) },
                    onHover = { tmdb.previewedTitle = title },
                )
            }
        }
        Column(Modifier.weight(1f)) {
            tmdb.previewedTitle?.let { previewed ->
                TmdbSuggestionPreview(
                    title = previewed,
                    onOpen = { onOpen(previewed) },
                    modifier = Modifier.fillMaxWidth(),
                )
            } ?: TmdbSuggestionPreviewHint(Modifier.fillMaxWidth())
        }
    }
    Text(
        text = localizedText("tmdbSuggestionHint"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

private fun TmdbState.isEmptyResult(query: String): Boolean {
    if (searching || searchError != null) return false
    if (suggestions.isNotEmpty()) return false
    return appliedQuery == query.trim()
}

@Composable
private fun SearchFilterRows(state: SearchState) {
    FilterRow(label = localizedText("filterCategory")) {
        CategoryChips(state.response.categories.map { it.value }, state.category) { state.category = it }
    }
    Spacer(Modifier.height(8.dp))
    FilterRow(label = localizedText("filterAudio")) {
        VoiceChips(
            voices = state.response.voices.map { it.value },
            available = state.response.voices.filter { it.available }.map { it.value },
            selected = state.voice,
            onSelect = { state.voice = it },
        )
    }
    Spacer(Modifier.height(8.dp))
    FilterRow(label = localizedText("filterQuality")) {
        QualityChips(
            selected = state.quality,
            available = state.response.qualities.filter { it.available }.map { it.value }.toSet(),
            onSelect = { state.quality = it },
        )
    }
    Spacer(Modifier.height(8.dp))
    FilterRow(label = localizedText("filterSeasons")) {
        SeasonChips(
            seasons = state.response.seasons.map { it.value },
            available = state.response.seasons.filter { it.available }.map { it.value }.toSet(),
            selected = state.season,
            onSelect = { state.season = it },
        )
    }
    Spacer(Modifier.height(8.dp))
    FilterRow(label = localizedText("filterSort")) {
        SortChips(
            selected = state.sort,
            descending = state.descending,
            onSortSelect = {
                if (state.sort == it) {
                    state.descending = !state.descending
                } else {
                    state.sort = it
                    state.descending = it.defaultDescending
                }
            },
        )
    }
}

@Composable
private fun SearchStatusRows(state: SearchState) {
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
            TextButton(onClick = { state.notice = null }) { Text(localizedText("close")) }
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
private fun ColumnScope.ResultsList(
    state: SearchState,
    adding: Set<String>,
    onOpen: (SearchResult) -> Unit,
    onWatch: (SearchResult) -> Unit,
) {
    Box(Modifier.fillMaxWidth().weight(1f)) {
        LazyColumn(
            state = state.listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(state.response.items) { result ->
                SearchResultItem(
                    result = result,
                    state = SearchResultItemState(
                        adding = result.torrentLink?.let { adding.contains(it) } == true,
                        evaluation = state.evaluations[result.key],
                        isBest = result.key == state.bestKey,
                    ),
                    onClick = { onOpen(result) },
                    onWatch = { onWatch(result) },
                )
            }
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(state.listState),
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
                // The mockup marks a TMDB-backed field so the source of the
                // suggestions is never in doubt.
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
