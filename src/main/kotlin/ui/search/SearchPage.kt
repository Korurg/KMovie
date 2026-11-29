package com.github.korurg.ui.search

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.jackett.JackettNotConfiguredException
import com.github.korurg.jackett.SearchFilters
import com.github.korurg.jackett.SearchResponse
import com.github.korurg.jackett.SearchService
import com.github.korurg.jackett.domain.SearchResult
import com.github.korurg.torrserver.TorrentAddService
import com.github.korurg.torrserver.domain.AddTorrentResult
import com.github.korurg.vlc.domain.PlaybackRequest
import com.github.korurg.vlc.PlaybackService
import com.github.korurg.ui.localizedText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds

/**
 * Search screen. All state lives in [SearchState], hoisted to the main window,
 * so switching to Settings and back keeps the query, filters, results and scroll.
 */
@Composable
fun SearchPage(
    state: SearchState = koinInject(),
    service: SearchService = koinInject(),
    addService: TorrentAddService = koinInject(),
    playService: PlaybackService = koinInject(),
) {
    val scope = rememberCoroutineScope()
    // Seeded from the applied query: after returning from Settings the local
    // remember is fresh, and an empty value would make filter changes no-ops.
    var debouncedQuery by remember { mutableStateOf(state.appliedQuery) }
    val adding by addService.inProgress.collectAsState()

    // Runs only when the query text really changes, not when the screen comes
    // back from Settings: `appliedQuery` keeps the results on a plain re-entry.
    LaunchedEffect(state.query) {
        if (state.query.trim() == state.appliedQuery && state.searched) return@LaunchedEffect
        debouncedQuery = ""
        state.response = SearchResponse()
        state.searched = false
        state.error = null
        state.resetFilters()
        state.loading = false
        val searchQuery = state.query.trim()
        if (searchQuery.length < 3) return@LaunchedEffect
        delay(600.milliseconds)
        debouncedQuery = searchQuery
    }

    LaunchedEffect(
        debouncedQuery,
        state.category,
        state.voice,
        state.quality,
        state.season,
        state.sort,
        state.descending,
        state.refreshGeneration
    ) {
        if (debouncedQuery.isEmpty()) return@LaunchedEffect
        val runKey = state.runKey(debouncedQuery)
        // Coming back to the screen restarts every effect; re-running the same
        // search would reset the scroll and lose the detail view.
        if (runKey == state.lastRunKey && state.searched) return@LaunchedEffect
        state.lastRunKey = runKey
        state.appliedQuery = debouncedQuery
        state.loading = true
        state.error = null
        try {
            state.response = service.search(
                query = debouncedQuery,
                filters = SearchFilters(state.category, state.voice, state.quality, state.season),
                sort = state.sort,
                descending = state.descending,
                refresh = state.refreshGeneration > 0
            )
            state.searched = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: JackettNotConfiguredException) {
            state.error = "searchConfigureJackett"
        } catch (_: Exception) {
            state.error = "searchFailed"
        } finally {
            state.loading = false
        }
    }

    fun watch(result: SearchResult) {
        if (result.torrentLink == null) return
        scope.launch {
            when (val outcome = addService.addAndResolve(result)) {
                is AddTorrentResult.Ready -> {
                    state.notice = "watching"
                    playService.play(
                        PlaybackRequest(
                            torrentHash = outcome.status.hash,
                            filePath = outcome.video.path,
                            fileIndex = outcome.video.id,
                            fallbackFile = outcome.video,
                        )
                    )
                }

                is AddTorrentResult.NoVideo -> state.notice = "torrentAddedNoVideo"
                is AddTorrentResult.Failed -> state.notice = outcome.messageKey
            }
        }
    }

    // A failed playback (VLC missing, stream not ready) is reported through the same
    // notice row the search already uses.
    val playbackNotice by playService.notices.collectAsState()
    LaunchedEffect(playbackNotice) {
        playbackNotice?.let {
            state.notice = it
            playService.consumeNotice()
        }
    }

    val openedResult = state.openedResult
    if (openedResult != null) {
        SearchResultDetails(
            result = openedResult,
            adding = openedResult.torrentLink?.let { adding.contains(it) } == true,
            onWatch = { watch(openedResult) },
            onBack = { state.openedResult = null }
        )
        return
    }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        SearchHeader(state) { state.refreshGeneration++ }
        Spacer(Modifier.height(12.dp))
        SearchFilterRows(state)
        Spacer(Modifier.height(12.dp))
        SearchStatusRows(state)
        Spacer(Modifier.height(8.dp))
        ResultsList(state, adding, onOpen = { result -> state.openedResult = result }, onWatch = ::watch)
    }
}

/** TorrServer category from the first digit of the Torznab group. */
private fun SearchResult.categoryKey(): String? = when (categories.firstOrNull()?.toIntOrNull()?.div(1000)) {
    2 -> "movie"
    5 -> "tv"
    3 -> "audio"
    7 -> "book"
    else -> null
}

@Composable
private fun SearchHeader(state: SearchState, onRefresh: () -> Unit) {
    Column {
        Text(localizedText("search"), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SearchField(
                value = state.query,
                onValueChange = { state.query = it },
                onClear = { state.query = "" },
                placeholder = localizedText("searchPlaceholder"),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                enabled = state.query.trim().length >= 3 && !state.loading,
                onClick = onRefresh
            ) {
                Icon(Icons.Default.Refresh, contentDescription = localizedText("refreshSearch"))
            }
            if (state.hasFilters) {
                TextButton(onClick = { state.resetFilters() }) {
                    Icon(
                        Icons.Default.FilterAltOff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(localizedText("resetFilters"))
                }
            }
        }
    }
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
            onSelect = { state.voice = it }
        )
    }
    Spacer(Modifier.height(8.dp))
    FilterRow(label = localizedText("filterQuality")) {
        QualityChips(
            selected = state.quality,
            available = state.response.qualities.filter { it.available }.map { it.value }.toSet(),
            onSelect = { state.quality = it }
        )
    }
    Spacer(Modifier.height(8.dp))
    FilterRow(label = localizedText("filterSeasons")) {
        SeasonChips(
            seasons = state.response.seasons.map { it.value },
            available = state.response.seasons.filter { it.available }.map { it.value }.toSet(),
            selected = state.season,
            onSelect = { state.season = it }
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
            }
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
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
    state.error?.let { Text(localizedText(it), color = MaterialTheme.colorScheme.error) }
    state.notice?.let { key ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = localizedText(key),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { state.notice = null }) { Text(localizedText("close")) }
        }
    }
    if (state.response.failedIndexers.isNotEmpty()) {
        val unknownIndexer = localizedText("unknownIndexer")
        val names = state.response.failedIndexers.joinToString { it.ifBlank { unknownIndexer } }
        Text(
            text = "${localizedText("indexersFailed")}: $names",
            color = MaterialTheme.colorScheme.tertiary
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
            modifier = Modifier.fillMaxSize()
        ) {
            items(state.response.items) { result ->
                SearchResultItem(
                    result = result,
                    adding = result.torrentLink?.let { adding.contains(it) } == true,
                    onClick = { onOpen(result) },
                    onWatch = { onWatch(result) }
                )
            }
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(state.listState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
        )
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.Close, contentDescription = localizedText("clear"))
                }
            }
        },
        modifier = modifier
    )
}
