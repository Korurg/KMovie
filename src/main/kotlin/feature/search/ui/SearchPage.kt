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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.audio.ui.AudioPickerDialogHost
import com.github.korurg.feature.audio.ui.rememberAudioPicker
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.jackett.ReleaseTitleParser
import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.categoryKey
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.library.LibraryAddService
import com.github.korurg.feature.library.WatchRelease
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.recommendation.ReleaseRecommender
import com.github.korurg.feature.recommendation.domain.MonitorSize
import com.github.korurg.feature.title.ui.SearchSource
import com.github.korurg.feature.title.ui.TitlePageHost
import com.github.korurg.feature.title.ui.TitlePageState
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.feature.title.ui.TmdbSuggestionPreview
import com.github.korurg.feature.title.ui.TmdbSuggestionPreviewHint
import com.github.korurg.feature.tmdb.TmdbGenreLoader
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.shared.language.LanguageState
import com.github.korurg.shared.media.MediaType
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.widgets.TmdbSuggestionRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
fun SearchPage(
    state: SearchState = koinInject(),
    service: SearchService = koinInject(),
    watchRelease: WatchRelease = koinInject(),
    addService: LibraryAddService = koinInject(),
    playService: PlaybackService = koinInject(),
    tmdbService: TmdbService = koinInject(),
    tmdbState: TmdbState = koinInject(),
    titlePage: TitlePageState = koinInject(),
    genreLoader: TmdbGenreLoader = koinInject(),
    language: LanguageState = koinInject(),
    audioService: AudioService = koinInject(),
    monitorSize: MonitorSize? = null,
    recommender: ReleaseRecommender = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val audioPicker = rememberAudioPicker()
    var currentAudioResult by remember { mutableStateOf<SearchResult?>(null) }
    val tmdbAvailable = tmdbService.available
    // Seeded from the applied query: after returning from Settings the local
    // remember is fresh, and an empty value would make filter changes no-ops.
    var debouncedQuery by remember { mutableStateOf(state.appliedQuery) }
    val adding by addService.inProgress.collectAsState()
    val currentLanguage by language.languageFlow.collectAsState()

    // Genres come from the database, loaded on start or from the settings screen.
    LaunchedEffect(tmdbAvailable, currentLanguage) {
        if (tmdbAvailable) {
            tmdbState.genreNames = genreLoader.genreNames(currentLanguage)
            genreLoader.refreshInBackground()
        }
    }

    // TMDB becomes the default source as soon as it is usable; an explicit choice
    // made by the user is respected afterwards.
    LaunchedEffect(tmdbAvailable) {
        if (!tmdbState.sourceChosen) {
            tmdbState.source = if (tmdbAvailable) SearchSource.TMDB else SearchSource.JACKETT
        }
    }

    // The three pipelines live in the controller; the page only hosts their effects.
    val controller = remember(service, tmdbService, recommender) {
        SearchController(state, tmdbState, service, tmdbService, recommender = recommender)
    }

    LaunchedEffect(state.query) {
        controller.debounceQuery { debouncedQuery = it }
    }

    LaunchedEffect(
        debouncedQuery,
        state.category,
        state.voice,
        state.quality,
        state.season,
        state.sort,
        state.descending,
        state.refreshGeneration,
        state.rankingRevision,
        tmdbState.source,
        monitorSize,
    ) {
        controller.runSearch(debouncedQuery, monitorSize)
    }

    LaunchedEffect(state.query, tmdbState.source, tmdbAvailable) {
        controller.loadSuggestions()
    }

    fun watch(result: SearchResult) {
        if (result.torrentLink == null) return
        currentAudioResult = result
        scope.launch {
            state.notice = watchRelease.watch(
                result = result,
                pickAudio = { options -> audioPicker.pick(options) },
            )
        }
    }

    /**
     * Opens a TMDB title.
     *
     * The card itself is loaded by [TitlePageHost], which owns the "TMDB optional"
     * logic; here only the entry point is chosen, so the same card opens from a
     * suggestion and from a Jackett result.
     */
    fun openTitle(title: TmdbTitle) {
        titlePage.open(
            TitleTarget.Tmdb(
                id = title.id,
                type = title.type,
                title = title.title,
                originalTitle = title.originalTitle,
                releaseYear = title.releaseYear,
            ),
        )
    }

    /** Opens a Jackett result as a title: its name and year are all the card needs. */
    fun openRelease(result: SearchResult) {
        val parsed = ReleaseTitleParser.parse(result.title)
        titlePage.open(
            TitleTarget.Release(
                name = parsed.name ?: result.title.orEmpty(),
                originalName = parsed.originalName,
                year = parsed.year ?: result.releaseYear,
                type = if (result.categoryKey() == "tv") MediaType.TV else MediaType.MOVIE,
            ),
        )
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

    if (titlePage.target != null) {
        TitlePageHost(
            state = titlePage,
            monitorSize = monitorSize,
            onBack = {
                // Back is one step: the card closes and the search screen itself
                // appears with its query, filters and scroll intact. Which screen the
                // card was opened from does not matter — it lives on search.
                titlePage.reset()
            },
        )
        return
    }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        SearchHeader(
            state = state,
            tmdb = tmdbState,
            tmdbAvailable = tmdbAvailable,
            onSourceChange = { chosen ->
                tmdbState.sourceChosen = true
                tmdbState.source = chosen
            },
            onRefresh = { state.refreshGeneration++ },
        )
        Spacer(Modifier.height(12.dp))

        if (tmdbAvailable && tmdbState.source == SearchSource.TMDB) {
            TmdbResults(
                state = state,
                tmdb = tmdbState,
                onOpen = ::openTitle,
            )
        } else {
            SearchFilterRows(state)
            Spacer(Modifier.height(12.dp))
            SearchStatusRows(state)
            Spacer(Modifier.height(8.dp))
            ResultsList(state, adding, onOpen = ::openRelease, onWatch = ::watch)
        }
    }

    AudioPickerDialogHost(
        picker = audioPicker,
        onRatingChange = { option, rating ->
            val updated = withContext(Dispatchers.IO) {
                runCatching { audioService.rate(option, rating) }.getOrNull()
                val result = currentAudioResult ?: return@withContext emptyList()
                runCatching { audioService.optionsFor(result) }.getOrDefault(emptyList())
            }
            state.rankingRevision++
            updated
        },
    )
}

@Composable
private fun SearchHeader(
    state: SearchState,
    tmdb: TmdbState,
    tmdbAvailable: Boolean,
    onSourceChange: (SearchSource) -> Unit,
    onRefresh: () -> Unit,
) {
    Column {
        Text(localizedText("search"), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(10.dp))
        if (tmdbAvailable) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SourceChip(
                    label = "TMDB",
                    selected = tmdb.source == SearchSource.TMDB,
                    onClick = { onSourceChange(SearchSource.TMDB) },
                )
                SourceChip(
                    label = localizedText("searchSourceJackett"),
                    selected = tmdb.source == SearchSource.JACKETT,
                    onClick = { onSourceChange(SearchSource.JACKETT) },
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
                placeholder = localizedText("searchPlaceholder"),
                showTmdbMark = tmdbAvailable && tmdb.source == SearchSource.TMDB,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            if (tmdbAvailable && tmdb.source == SearchSource.TMDB) {
                if (tmdb.searching) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(8.dp))
                }
            } else {
                IconButton(
                    enabled = state.query.trim().length >= 3 && !state.loading,
                    onClick = onRefresh,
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
    if (state.query.trim().length < 3) {
        Text(
            text = localizedText("tmdbSearchHint"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    if (!tmdb.searching &&
        tmdb.suggestions.isEmpty() &&
        tmdb.appliedQuery == state.query.trim() &&
        tmdb.searchError == null
    ) {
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
                    adding = result.torrentLink?.let { adding.contains(it) } == true,
                    evaluation = state.evaluations[result.key],
                    isBest = result.key == state.bestKey,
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
    placeholder: String,
    showTmdbMark: Boolean = false,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The mockup marks a TMDB-backed field so the source of the
                // suggestions is never in doubt.
                if (showTmdbMark) {
                    Surface(
                        color = Color(0x2264B5F6),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = "TMDB",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF64B5F6),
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
