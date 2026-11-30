package com.github.korurg.ui.tmdb

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.jackett.JackettNotConfiguredException
import com.github.korurg.jackett.SearchService
import com.github.korurg.jackett.domain.SearchFilters
import com.github.korurg.jackett.domain.SearchResponse
import com.github.korurg.jackett.domain.SearchResult
import com.github.korurg.jackett.domain.SortOption
import com.github.korurg.tmdb.ReleaseQuery
import com.github.korurg.tmdb.domain.TmdbTitle
import com.github.korurg.tmdb.domain.TmdbTitleDetails
import com.github.korurg.tmdb.releaseQueryFor
import com.github.korurg.torrserver.TorrentAddService
import com.github.korurg.torrserver.domain.AddTorrentResult
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.search.CategoryChips
import com.github.korurg.ui.search.FilterRow
import com.github.korurg.ui.search.QualityChips
import com.github.korurg.ui.search.SeasonChips
import com.github.korurg.ui.search.SortChips
import com.github.korurg.ui.search.VoiceChips
import com.github.korurg.vlc.PlaybackService
import com.github.korurg.vlc.domain.PlaybackRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Detail view of a TMDB title: facts, overview and the Jackett releases found for it.
 *
 * It is deliberately the same shape as the Jackett detail screen — the same quality,
 * audio, season and sort chips — because it answers the same question ("which release
 * do I watch?"). The difference is the source of the list: it is built from a Jackett
 * query of the title's localized name and year, and the title itself is stored in the
 * database the first time one of its releases is watched.
 */
@Composable
fun TmdbTitlePage(
    title: TmdbTitle,
    details: TmdbTitleDetails?,
    detailsLoading: Boolean,
    detailsError: String?,
    genreNames: Map<Int, String>,
    onBack: () -> Unit,
    onRetryDetails: () -> Unit,
    addService: TorrentAddService = koinInject(),
    searchService: SearchService = koinInject(),
    playService: PlaybackService = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val adding by addService.inProgress.collectAsState()

    // Jackett is asked in the UI language: TMDB already localized both `details.title`
    // and the search result's `title`, so a Russian interface searches Russian names.
    val releaseQuery = remember(details, title) {
        details?.let(::releaseQueryFor) ?: ReleaseQuery(title.title, title.releaseYear)
    }

    // If TMDB details could not be loaded, the title from the search result is
    // enough to store on Watch: the row would otherwise never appear in the library.
    val titleToStore = remember(details, title) {
        details ?: TmdbTitleDetails(
            id = title.id,
            type = title.type,
            title = title.title,
            originalTitle = title.originalTitle,
            overview = title.overview,
            tagline = "",
            posterPath = title.posterPath,
            backdropPath = title.backdropPath,
            releaseYear = title.releaseYear,
            voteAverage = title.voteAverage,
            voteCount = title.voteCount,
            genres = emptyList(),
            countries = emptyList(),
            minutes = null,
            seasons = emptyList(),
            numberOfSeasons = null,
            numberOfEpisodes = null,
            imdbId = null,
            cast = emptyList(),
            directors = emptyList(),
            homepage = null,
        )
    }

    var response by remember(title.key) { mutableStateOf(SearchResponse()) }
    var loading by remember(title.key) { mutableStateOf(false) }
    var searched by remember(title.key) { mutableStateOf(false) }
    var error by remember(title.key) { mutableStateOf<String?>(null) }
    var category by remember(title.key) { mutableStateOf<String?>(null) }
    var voice by remember(title.key) { mutableStateOf<String?>(null) }
    var quality by remember(title.key) { mutableStateOf<com.github.korurg.shared.video.VideoQuality?>(null) }
    var season by remember(title.key) { mutableStateOf<Int?>(null) }
    var sort by remember(title.key) { mutableStateOf(SortOption.PEERS) }
    var descending by remember(title.key) { mutableStateOf(SortOption.PEERS.defaultDescending) }

    suspend fun runSearch(refresh: Boolean = false) {
        loading = true
        error = null
        try {
            response = searchService.search(
                query = releaseQuery.text,
                filters = SearchFilters(category, voice, quality, season),
                sort = sort,
                descending = descending,
                refresh = refresh,
            )
            searched = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: JackettNotConfiguredException) {
            error = "searchConfigureJackett"
        } catch (_: Exception) {
            error = "searchFailed"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(releaseQuery.text, category, voice, quality, season, sort, descending) {
        runSearch()
    }

    var notice by remember(title.key) { mutableStateOf<String?>(null) }

    fun watch(result: SearchResult) {
        scope.launch {
            when (val outcome = addService.addAndResolve(result, titleToStore)) {
                is AddTorrentResult.Ready -> playService.play(
                    PlaybackRequest(
                        torrentHash = outcome.status.hash,
                        filePath = outcome.video.path,
                        fileIndex = outcome.video.id,
                        fallbackFile = outcome.video,
                    )
                )

                is AddTorrentResult.NoVideo -> notice = "torrentAddedNoVideo"
                is AddTorrentResult.Failed -> notice = outcome.messageKey
            }
        }
    }

    // A failed playback (VLC missing, server down) must be visible here too: the
    // Watch button gives no other feedback when nothing opens.
    val playbackNotice by playService.notices.collectAsState()
    LaunchedEffect(playbackNotice) {
        playbackNotice?.let {
            notice = it
            playService.consumeNotice()
        }
    }

    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = localizedText("back"))
            }
            Text(
                text = localizedText("tmdbItemSearch"),
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { scope.launch { runSearch(refresh = true) } }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(localizedText("refresh"))
            }
        }

        TitleHero(
            title = title,
            details = details,
            detailsLoading = detailsLoading,
            detailsError = detailsError,
            genreNames = genreNames,
            releaseQuery = releaseQuery,
            onRetryDetails = onRetryDetails,
        )

        ReleaseFilters(
            response = response,
            category = category,
            voice = voice,
            quality = quality,
            season = season,
            sort = sort,
            descending = descending,
            onCategory = { category = it },
            onVoice = { voice = it },
            onQuality = { quality = it },
            onSeason = { season = it },
            onSort = {
                if (sort == it) descending = !descending else {
                    sort = it
                    descending = it.defaultDescending
                }
            },
        )

        when {
            loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text(localizedText("searching"), color = MaterialTheme.colorScheme.primary)
            }

            error != null -> Text(localizedText(error!!), color = MaterialTheme.colorScheme.error)

            searched && response.items.isEmpty() -> Text(
                text = localizedText("tmdbNoReleases"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        notice?.let { key ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = localizedText(key),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { notice = null }) { Text(localizedText("close")) }
            }
        }

        Box(Modifier.fillMaxWidth().weight(1f)) {
            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(response.items, key = { it.key }) { result ->
                    ReleaseRow(
                        result = result,
                        adding = result.torrentLink?.let { adding.contains(it) } == true,
                        onWatch = { watch(result) }
                    )
                }
            }
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(listState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
            )
        }

        Text(
            text = localizedText("tmdbReleasesHint"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TitleHero(
    title: TmdbTitle,
    details: TmdbTitleDetails?,
    detailsLoading: Boolean,
    detailsError: String?,
    genreNames: Map<Int, String>,
    releaseQuery: ReleaseQuery,
    onRetryDetails: () -> Unit,
) {
    Surface(
        color = Color(0xFF243342),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TmdbPoster(
                posterPath = title.posterPath,
                fallbackText = title.releaseYear?.toString(),
                modifier = Modifier.size(width = 74.dp, height = 110.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    RatingBadge(title.voteAverage)
                }
                title.originalTitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MediaBadge(title.type)
                    title.releaseYear?.let {
                        Text(
                            it.toString(), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    details?.minutes?.let {
                        Text(
                            formatMinutes(it), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    details?.countries?.firstOrNull()?.let {
                        Text(
                            it, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                details?.numberOfSeasons?.takeIf { it > 0 }?.let { seasons ->
                    Text(
                        text = localizedText("tmdbSeasonsLine")
                            .replace("{seasons}", seasons.toString())
                            .replace("{episodes}", (details.numberOfEpisodes ?: 0).toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val genres = details?.genres?.map { it.name }.orEmpty().ifEmpty {
                    title.genreIds.mapNotNull { genreNames[it] }
                }
                if (genres.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        genres.forEach { GenrePill(it) }
                    }
                }
                val overview = details?.overview?.takeIf { it.isNotBlank() } ?: title.overview
                if (overview.isNotBlank()) {
                    Text(
                        text = overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (detailsLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            localizedText("tmdbLoadingDetails"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (detailsError != null) {
                    TextButton(onClick = onRetryDetails) {
                        Text(localizedText("tmdbDetailsFailed"))
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = localizedText("tmdbJackettQuery"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = releaseQuery.text,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun ReleaseFilters(
    response: SearchResponse,
    category: String?,
    voice: String?,
    quality: com.github.korurg.shared.video.VideoQuality?,
    season: Int?,
    sort: SortOption,
    descending: Boolean,
    onCategory: (String?) -> Unit,
    onVoice: (String?) -> Unit,
    onQuality: (com.github.korurg.shared.video.VideoQuality?) -> Unit,
    onSeason: (Int?) -> Unit,
    onSort: (SortOption) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterRow(label = localizedText("filterCategory")) {
            CategoryChips(response.categories.map { it.value }, category, onCategory)
        }
        FilterRow(label = localizedText("filterAudio")) {
            VoiceChips(
                voices = response.voices.map { it.value },
                available = response.voices.filter { it.available }.map { it.value },
                selected = voice,
                onSelect = onVoice,
            )
        }
        FilterRow(label = localizedText("filterQuality")) {
            QualityChips(
                selected = quality,
                available = response.qualities.filter { it.available }.map { it.value }.toSet(),
                onSelect = onQuality,
            )
        }
        if (response.seasons.any { it.value > 0 }) {
            FilterRow(label = localizedText("filterSeasons")) {
                SeasonChips(
                    seasons = response.seasons.map { it.value }.filter { it > 0 },
                    available = response.seasons.filter { it.available }.map { it.value }.toSet(),
                    selected = season,
                    onSelect = onSeason,
                )
            }
        }
        FilterRow(label = localizedText("filterSort")) {
            SortChips(sort, descending, onSort)
        }
    }
}

@Composable
private fun ReleaseRow(
    result: SearchResult,
    adding: Boolean,
    onWatch: () -> Unit,
) {
    Surface(
        color = Color(0xFF243342),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = result.title ?: localizedText("untitled"),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(com.github.korurg.ui.formatSize(result.size ?: 0))
                        result.tracker?.let { append(" · ").append(it) }
                        result.seeders?.let { append(" · ▲ ").append(it) }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (result.audio.isNotEmpty()) {
                    Text(
                        text = result.audio.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Button(onClick = onWatch, enabled = !adding && result.torrentLink != null) {
                if (adding) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(5.dp))
                Text(localizedText("watch"))
            }
        }
    }
}

@Composable
private fun formatMinutes(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return if (hours > 0) "${hours}h ${rest}m" else "${rest}m"
}
