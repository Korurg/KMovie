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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.home.domain.ContinueWatchingItem
import com.github.korurg.feature.home.domain.HomePopularTitle
import com.github.korurg.feature.search.domain.SearchOpenTarget
import com.github.korurg.feature.search.ui.HomeSearchHost
import com.github.korurg.feature.taste.ui.TasteSurveyHost
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.theme.PosterPlaceholderEnd
import com.github.korurg.ui.theme.PosterPlaceholderStart
import com.github.korurg.ui.widgets.Poster
import com.github.korurg.ui.widgets.RatingBadge
import com.github.korurg.ui.widgets.SkeletonBox
import org.koin.compose.koinInject

/**
 * Home screen.
 *
 * Top to bottom: the search block of the search feature, the taste survey card of
 * the taste feature, "continue watching", then — when a TMDB integration is
 * available — the popular films and popular series rails. Without TMDB the rails are
 * absent; the continue-watching cards still show the posters already in the on-disk
 * cache, because a linked title carries its poster path even when the network is down.
 */
@Composable
fun HomePage(
    onOpenContinue: (ContinueWatchingItem) -> Unit,
    onOpenPopular: (HomePopularTitle) -> Unit,
    onOpenSearchTitle: (SearchOpenTarget) -> Unit,
    stateHolder: HomeStateHolder = koinInject(),
) {
    val state by stateHolder.state.collectAsState()
    DisposableEffect(stateHolder) {
        stateHolder.onScreenEntered()
        onDispose { stateHolder.onScreenExited() }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(localizedText("home"), style = MaterialTheme.typography.headlineMedium)
        HomeSearchHost(onOpenTitle = onOpenSearchTitle)
        TasteSurveyHost()

        ContinueWatchingRail(
            items = state.continueWatching,
            loading = state.loadingContinue,
            onPlay = onOpenContinue,
        )

        if (state.tmdbAvailable) {
            PopularSection(
                state = state,
                onOpen = onOpenPopular,
                onRetry = stateHolder::onPopularRetry,
            )
        }
    }
}

@Composable
private fun PopularSection(state: HomeUiState, onOpen: (HomePopularTitle) -> Unit, onRetry: () -> Unit) {
    state.popularError?.let { error ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(localizedText(error), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onRetry) {
                Text(localizedText("retry"))
            }
        }
    }
    val moviesListState = rememberLazyListState()
    val seriesListState = rememberLazyListState()
    PopularRail(
        title = localizedText("tmdbPopularMovies"),
        items = state.popularMovies,
        loading = state.popularLoading,
        listState = moviesListState,
        onOpen = onOpen,
    )
    PopularRail(
        title = localizedText("tmdbPopularSeries"),
        items = state.popularSeries,
        loading = state.popularLoading,
        listState = seriesListState,
        onOpen = onOpen,
    )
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
        val showSkeleton = items.isEmpty() && loading
        // Top alignment is explicit: the cards are equal height by construction, and this
        // keeps a future variable-height card from stretching its neighbours.
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (showSkeleton) {
                items(CONTINUE_SKELETON_COUNT) { ContinueWatchingSkeletonCard() }
            } else {
                items(items, key = { it.torrentHash + it.filePath }) { item ->
                    ContinueWatchingCard(
                        item = item,
                        onPlay = { onPlay(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingSkeletonCard() {
    Surface(
        color = CardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.width(CARD_WIDTH),
    ) {
        Column {
            SkeletonBox(
                Modifier.fillMaxWidth().height(POSTER_HEIGHT),
                RoundedCornerShape(6.dp),
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SkeletonBox(Modifier.fillMaxWidth().height(16.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.width(120.dp).height(16.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.width(90.dp).height(12.dp), RoundedCornerShape(4.dp))
                SkeletonBox(
                    Modifier.fillMaxWidth().height(PROGRESS_HEIGHT),
                    RoundedCornerShape(2.dp),
                )
                SkeletonBox(Modifier.width(64.dp).height(12.dp), RoundedCornerShape(4.dp))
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
                ContinueWatchingPoster(item)
            }
            ContinueWatchingDetails(item)
        }
    }
}

@Composable
private fun ContinueWatchingPoster(item: ContinueWatchingItem) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(POSTER_HEIGHT)
            .background(Brush.linearGradient(listOf(PosterPlaceholderStart, PosterPlaceholderEnd)))
            .padding(10.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = (item.quality ?: item.tracker).orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun ContinueWatchingDetails(item: ContinueWatchingItem) {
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

private val CARD_WIDTH = 180.dp
private val POSTER_HEIGHT = 240.dp
private val PROGRESS_HEIGHT = 3.dp
private val POPULAR_CARD_WIDTH = 128.dp
private val POPULAR_POSTER_HEIGHT = 192.dp
private const val CONTINUE_SKELETON_COUNT = 6
private const val POPULAR_SKELETON_COUNT = 7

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
    items: List<HomePopularTitle>,
    loading: Boolean,
    listState: LazyListState,
    onOpen: (HomePopularTitle) -> Unit,
) {
    if (!loading && items.isEmpty()) return
    val showSkeleton = loading && items.isEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
        LazyRow(state = listState, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showSkeleton) {
                items(POPULAR_SKELETON_COUNT) { PopularSkeletonCard() }
            } else {
                items(items, key = { "${it.type.apiValue}:${it.id}" }) { item ->
                    PopularCard(item, onOpen = { onOpen(item) })
                }
            }
        }
    }
}

@Composable
private fun PopularSkeletonCard() {
    Column(
        modifier = Modifier.width(POPULAR_CARD_WIDTH),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SkeletonBox(
            Modifier.fillMaxWidth().height(POPULAR_POSTER_HEIGHT),
            RoundedCornerShape(6.dp),
        )
        SkeletonBox(Modifier.fillMaxWidth().height(14.dp), RoundedCornerShape(4.dp))
        SkeletonBox(Modifier.width(90.dp).height(14.dp), RoundedCornerShape(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SkeletonBox(Modifier.width(28.dp).height(10.dp), RoundedCornerShape(4.dp))
            SkeletonBox(Modifier.width(34.dp).height(14.dp), RoundedCornerShape(7.dp))
        }
    }
}

@Composable
private fun PopularCard(item: HomePopularTitle, onOpen: () -> Unit) {
    Column(
        modifier = Modifier.width(POPULAR_CARD_WIDTH).clickable(onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Poster(
            posterPath = item.posterPath,
            fallbackText = item.releaseYear?.toString(),
            modifier = Modifier.width(POPULAR_CARD_WIDTH).height(POPULAR_POSTER_HEIGHT),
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
