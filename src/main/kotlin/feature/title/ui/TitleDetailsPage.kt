package com.github.korurg.feature.title.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleFact
import com.github.korurg.feature.title.domain.TitleRelease
import com.github.korurg.feature.title.domain.TitleReleaseEvaluation
import com.github.korurg.feature.title.domain.TitleReleaseResponse
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.format.formatSize
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.CardColor

/**
 * The title card: one column, top to bottom.
 *
 * The order is the same for a film and for a series, which is what the layout was
 * chosen for: header, series block (absent for a film), reference row, releases.
 * Only one thing differs between the two media types, and it is content, not layout:
 * a series has episodes.
 *
 * The page works with and without TMDB. [model] is built by the caller from whatever
 * answered, and every block disappears when it has nothing to show, so a release-only
 * title is the same screen with fewer sections rather than a separate screen.
 */
@Composable
fun TitleDetailsPage(
    model: TitleDetailsModel,
    actions: TitleDetailsActions,
    /** Torrent links that are being added right now; the Watch buttons stay disabled. */
    adding: Set<String> = emptySet(),
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TitleDetailsHeader(model.card, actions)
        Box(Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(CardBlockSpacing),
                modifier = Modifier.fillMaxSize(),
            ) {
                heroItem(model, actions, adding)
                episodesItem(model, actions)
                // The torrent the library already holds: above the releases, because
                // it answers "do I have to add anything here?" before the list asks
                // the user to pick one. Collapsed to a single row by default.
                item(key = "torrent") {
                    TitleTorrentBlock(model.torrents, currentHash = model.currentTorrentHash)
                }
                referenceItem(model)
                releasesHeaderItem(model, actions)
                releaseListItems(model, actions, adding)
                noticeItem(model, actions)
            }
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(listState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun TitleDetailsHeader(card: TitleCardModel, actions: TitleDetailsActions) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onClick = actions.onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = localizedText("back"))
        }
        Text(
            card.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        TextButton(onClick = actions.onRefresh) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(localizedText("refresh"))
        }
    }
}

/** The director and IMDb lines under the cast, as the mockup shows them. */
internal fun TitleCardModel.referenceFooter(): List<TitleFact> = buildList {
    directors.firstOrNull()?.let { add(TitleFact("director", it)) }
    imdbId?.let { add(TitleFact("imdb", it)) }
}

/** The season/episode the resume note stopped at, when it named one. */
internal fun TitleCardModel.ResumeFile.stoppedRef(): EpisodeRef? = season?.let { EpisodeRef(it, episode) }

/**
 * Filters of the release list.
 *
 * The season chip is shown only for a series: a film has no seasons, and an always
 * present empty filter row was what made the film version look unfinished.
 */
@Composable
internal fun ReleaseFiltersRow(
    response: TitleReleaseResponse,
    hasSeasons: Boolean,
    filters: ReleaseFilters,
    onFilterChange: (ReleaseFilters) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterRow(label = localizedText("filterCategory")) {
            CategoryChips(response.categories.map { it.value }, filters.category) {
                onFilterChange(filters.copy(category = it))
            }
        }
        FilterRow(label = localizedText("filterAudio")) {
            VoiceChips(
                voices = response.voices.map { it.value },
                available = response.voices.filter { it.available }.map { it.value },
                selected = filters.voice,
                onSelect = { onFilterChange(filters.copy(voice = it)) },
            )
        }
        FilterRow(label = localizedText("filterQuality")) {
            QualityChips(
                selected = filters.quality,
                available = response.qualities.filter { it.available }.map { it.value }.toSet(),
                onSelect = { onFilterChange(filters.copy(quality = it)) },
            )
        }
        if (hasSeasons && response.seasons.any { it.value > 0 }) {
            FilterRow(label = localizedText("filterSeasons")) {
                SeasonChips(
                    seasons = response.seasons.map { it.value }.filter { it > 0 },
                    available = response.seasons.filter { it.available }.map { it.value }.toSet(),
                    selected = filters.season,
                    onSelect = { onFilterChange(filters.copy(season = it)) },
                )
            }
        }
        FilterRow(label = localizedText("filterSort")) {
            SortChips(filters.sort, filters.descending) { sort ->
                if (filters.sort == sort) {
                    onFilterChange(filters.copy(descending = !filters.descending))
                } else {
                    onFilterChange(filters.copy(sort = sort, descending = sort.defaultDescending))
                }
            }
        }
    }
}

/** One release: its name on a full-width line, size and peers on the right. */
internal fun pickBestRelease(
    items: List<TitleRelease>,
    bestKey: String?,
    evaluations: Map<String, TitleReleaseEvaluation>,
): TitleRelease? {
    if (items.isEmpty()) return null
    bestKey?.let { key -> items.firstOrNull { it.key == key }?.let { return it } }
    val scored = items.filter { it.key in evaluations }
    if (scored.isNotEmpty()) {
        return scored.maxByOrNull { evaluations.getValue(it.key).score } ?: items.first()
    }
    return items.first()
}

@Composable
internal fun ReleaseRow(
    result: TitleRelease,
    adding: Boolean,
    onWatch: () -> Unit,
    evaluation: TitleReleaseEvaluation? = null,
    isBest: Boolean = false,
) {
    Surface(
        color = CardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = result.title ?: localizedText("untitled"),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isBest) ReleaseBestBadge()
                }
                Text(
                    text = buildString {
                        append(formatSize(result.size ?: 0))
                        result.tracker?.let { append(" · ").append(it) }
                        result.seeders?.let { append(" · ▲ ").append(it) }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                evaluation?.let { ReleaseMetrics(it) }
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
