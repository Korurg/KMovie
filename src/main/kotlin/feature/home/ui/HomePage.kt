package com.github.korurg.feature.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.home.HomeController
import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.title.ui.SearchSource
import com.github.korurg.feature.title.ui.TitlePageState
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.shared.language.LanguageState
import com.github.korurg.ui.MessageKey
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.widgets.Poster
import com.github.korurg.ui.widgets.RatingBadge
import kotlinx.coroutines.delay
import org.koin.compose.koinInject

/**
 * Home screen.
 *
 * Top to bottom: "continue watching", then — when a TMDB integration is available —
 * the popular films and popular series rails. Without TMDB the rails are absent; the
 * continue-watching cards still show the posters already in the on-disk cache, because
 * a linked title carries its poster path even when the network is down.
 */
@Composable
fun HomePage(
    onOpenTmdbTitle: (TmdbTitle) -> Unit,
    onOpenContinue: () -> Unit,
    controller: HomeController = koinInject(),
    tmdbState: TmdbState = koinInject(),
    playService: PlaybackService = koinInject(),
    titlePage: TitlePageState = koinInject(),
    language: LanguageState = koinInject(),
) {
    val scope = rememberCoroutineScope()
    val tmdbAvailable = controller.tmdbAvailable
    var continueWatching by remember { mutableStateOf<List<ContinueWatchingItem>>(emptyList()) }
    var loadingContinue by remember { mutableStateOf(true) }
    var popularRetry by remember { mutableStateOf(0) }
    val activePlayback by playService.active.collectAsState()
    val currentLanguage by language.languageFlow.collectAsState()
    // Refreshed when the screen appears and when a session ends: the position just
    // watched is the freshest entry of the rail.
    LaunchedEffect(activePlayback) {
        loadingContinue = true
        continueWatching = controller.loadContinueWatching()
        loadingContinue = false
    }

    LaunchedEffect(tmdbAvailable, currentLanguage) {
        controller.loadGenres(currentLanguage)
    }

    // Popular lists come from the database cache: refreshed at most once per three
    // days, so the screen re-reads them on every visit without a network round trip.
    // The cache is per language, so switching the language reloads the rails. TMDB may
    // be unreachable on start (no network or the proxy still starting), so a transient
    // failure keeps retrying without leaving the screen; the button retries any error.
    // A non-transient error (a rejected key) waits for the user: retrying cannot fix it.
    LaunchedEffect(tmdbAvailable, currentLanguage, popularRetry) {
        controller.loadPopular(currentLanguage)
        while (tmdbAvailable && tmdbState.popularError == MessageKey.TMDB_UNREACHABLE) {
            delay(POPULAR_RETRY_DELAY_MS)
            controller.loadPopular(currentLanguage)
        }
    }

    /**
     * The rail opens the card of the title instead of starting the player.
     *
     * Continuing is the card's first button now, and the card is what shows the other
     * episodes and releases of the title: pressing the rail card is "open what I was
     * watching", not "resume this exact file blindly".
     */
    fun openContinue(item: ContinueWatchingItem) {
        titlePage.open(
            TitleTarget.Resume(
                torrentHash = item.torrentHash,
                filePath = item.filePath,
                fileName = item.filePath.substringAfterLast('/'),
                name = item.title,
                year = null,
                type = item.mediaType,
                season = item.season,
                episode = item.episode,
            ),
        )
        onOpenContinue()
    }

    fun openPopular(title: TmdbTitle) {
        // The card lives in the search screen's state; opening it from home switches
        // there, so one place owns the open title.
        tmdbState.source = SearchSource.TMDB
        onOpenTmdbTitle(title)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(localizedText("home"), style = MaterialTheme.typography.headlineMedium)

        ContinueWatchingRail(
            items = continueWatching,
            loading = loadingContinue,
            onPlay = ::openContinue,
        )

        if (tmdbAvailable) {
            tmdbState.popularError?.let { error ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(localizedText(error), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { popularRetry++ }) {
                        Text(localizedText("retry"))
                    }
                }
            }
            PopularRail(
                title = localizedText("tmdbPopularMovies"),
                items = tmdbState.popularMovies,
                loading = tmdbState.popularLoading,
                listState = tmdbState.moviesListState,
                onOpen = ::openPopular,
            )
            PopularRail(
                title = localizedText("tmdbPopularSeries"),
                items = tmdbState.popularSeries,
                loading = tmdbState.popularLoading,
                listState = tmdbState.seriesListState,
                onOpen = ::openPopular,
            )
        }
    }
}

/** Placeholder card when nothing has been watched yet. */
@Composable
private fun ContinueWatchingRail(
    items: List<ContinueWatchingItem>,
    loading: Boolean,
    onPlay: (ContinueWatchingItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(localizedText("homeContinueWatching"), style = MaterialTheme.typography.titleMedium)
        if (items.isEmpty() && !loading) {
            Text(
                text = localizedText("homeContinueWatchingEmpty"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        // Top alignment is explicit: the cards are equal height by construction, and this
        // keeps a future variable-height card from stretching its neighbours.
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            items(items, key = { it.torrentHash + it.filePath }) { item ->
                ContinueWatchingCard(
                    item = item,
                    onPlay = { onPlay(item) },
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(item: ContinueWatchingItem, onPlay: () -> Unit) {
    Surface(
        color = CardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.width(CARD_WIDTH).clickable(onClick = onPlay),
    ) {
        Column {
            // The poster path lives in the database and the image in the on-disk cache,
            // so a linked title keeps its poster with the TMDB integration switched off
            // or unreachable. Only a title never linked through TMDB has no path, and
            // the card then shows the release title and its quality badge instead.
            if (item.tmdbPosterPath != null) {
                Poster(
                    posterPath = item.tmdbPosterPath,
                    fallbackText = null,
                    modifier = Modifier.fillMaxWidth().height(POSTER_HEIGHT),
                    size = "w342",
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(POSTER_HEIGHT)
                        .background(Brush.linearGradient(listOf(Color(0xFF33536A), Color(0xFF1E3040))))
                        .padding(10.dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    Text(
                        text = item.quality ?: item.tracker ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }
            // Every element below reserves its slot even when it has nothing to show: a
            // fixed number of lines for the title, an empty tracker line, an empty bar.
            // The cards are then equal height by construction, without hard-coding a total
            // that would clip content under a larger system font or a longer translation.
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    // Two lines are reserved even for a short title, so the rows below
                    // line up across the rail.
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                // Rendered even when empty: it holds its line's height for every card.
                // For a series it names the season and episode the user stopped at,
                // before the tracker, so the rail answers "where was I?" at a glance.
                Text(
                    text = item.subtitle(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // The bar is a fixed row, swapped for an empty box when there is no
                // progress, never removed, or the cards around it would shrink. A
                // finished item keeps its bar too: "finished" is a share of the length,
                // so the last minutes may still be waiting and the user should see it.
                Box(modifier = Modifier.fillMaxWidth().height(PROGRESS_HEIGHT)) {
                    if (item.durationSeconds > 0) {
                        LinearProgressIndicator(
                            progress = { (item.positionSeconds.toFloat() / item.durationSeconds).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(PROGRESS_HEIGHT),
                        )
                    }
                }
                Text(
                    text = if (item.finished) {
                        localizedText("homeWatched") + " · " + localizedText("homeResume")
                    } else {
                        localizedText("homeResume")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
    }
}

private val CARD_WIDTH = 180.dp
private val POSTER_HEIGHT = 240.dp
private val PROGRESS_HEIGHT = 3.dp
private const val POPULAR_RETRY_DELAY_MS = 5_000L

/** `Season 2 · Episode 5 · tracker` for a series, just the tracker for a film. */
@Composable
private fun ContinueWatchingItem.subtitle(): String {
    val stopped = when {
        season != null && episode != null ->
            localizedText("homeSeasonEpisode", "season" to season, "episode" to episode)

        season != null ->
            localizedText("seasonNumber", "number" to season)

        else -> null
    }
    return listOfNotNull(stopped, tracker?.takeIf { it.isNotBlank() }).joinToString(" · ")
}

@Composable
private fun PopularRail(
    title: String,
    items: List<TmdbTitle>,
    loading: Boolean,
    listState: LazyListState,
    onOpen: (TmdbTitle) -> Unit,
) {
    if (!loading && items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        LazyRow(state = listState, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items, key = { it.key }) { item ->
                PopularCard(item, onOpen = { onOpen(item) })
            }
        }
    }
}

@Composable
private fun PopularCard(item: TmdbTitle, onOpen: () -> Unit) {
    Column(
        modifier = Modifier.width(128.dp).clickable(onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Poster(
            posterPath = item.posterPath,
            fallbackText = item.releaseYear?.toString(),
            modifier = Modifier.width(128.dp).height(192.dp),
            size = "w342",
        )
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item.releaseYear?.let {
                Text(
                    text = it.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RatingBadge(item.voteAverage)
        }
    }
}
