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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.episodes.domain.CardFact
import com.github.korurg.feature.episodes.domain.EpisodeRef
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.jackett.domain.SearchResponse
import com.github.korurg.feature.jackett.domain.SearchResult
import com.github.korurg.feature.recommendation.domain.ReleaseEvaluation
import com.github.korurg.feature.recommendation.ui.ReleaseBestBadge
import com.github.korurg.feature.recommendation.ui.ReleaseMetrics
import com.github.korurg.feature.search.ui.CategoryChips
import com.github.korurg.feature.search.ui.FilterRow
import com.github.korurg.feature.search.ui.QualityChips
import com.github.korurg.feature.search.ui.SeasonChips
import com.github.korurg.feature.search.ui.SortChips
import com.github.korurg.feature.search.ui.VoiceChips
import com.github.korurg.ui.formatSize
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.theme.CardColor

/**
 * The title card: one column, top to bottom.
 *
 * The order is the same for a film and for a series, which is what the layout was
 * chosen for: header, series block (absent for a film), reference row, releases.
 * Only one thing differs between the two media types, and it is content, not layout:
 * a series has episodes.
 *
 * The page works with and without TMDB. [card] is built by the caller from whatever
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
    val card = model.card
    val episodes = model.episodes
    val response = model.response
    val releaseQuery = model.releaseQuery
    val filters = model.filters

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

        Box(Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(CardBlockSpacing),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "hero") {
                    // The hero continues what the user stopped at: the resume note
                    // the card was opened from, else the next episode of the series
                    // (even a season not downloaded yet, then it starts the best
                    // release of that season), else the best found release. A title
                    // with none of the three has no button at all.
                    val resumeFile = card.resumeFile
                    val resumeRef = resumeFile?.stoppedRef()
                    // A card opened from the Continue Watching rail keeps its resume note
                    // as long as that episode is unfinished; once it is watched, the
                    // hero must follow upNext (including the next season).
                    val resumeRow = resumeFile?.let { file ->
                        episodes.seasons.asSequence()
                            .flatMap { it.episodes.asSequence() }
                            .firstOrNull { row ->
                                (resumeRef != null && row.ref == resumeRef) ||
                                    row.filePath == file.filePath ||
                                    row.fileName == file.fileName
                            }
                    }
                    val activeResume = resumeFile?.takeIf { resumeRow?.progress?.watchedToEnd != true }
                    val next = episodes.upNext
                    val seriesRow = next ?: episodes.continueWatching
                    val targetSeason = next?.ref?.season
                    val seasonFilterMatches = targetSeason == null ||
                        model.filters.season == null ||
                        model.filters.season == targetSeason
                    val releasesReady = !model.loading &&
                        seasonFilterMatches &&
                        (targetSeason == null || model.responseSeason == targetSeason)
                    val bestRelease = if (releasesReady) {
                        val candidates = if (targetSeason != null) {
                            response.items.filter { it.seasons.isEmpty() || targetSeason in it.seasons }
                        } else {
                            response.items
                        }
                        pickBestRelease(candidates, model.bestKey, model.evaluations)
                    } else {
                        null
                    }
                    val action: HeroAction?
                    val onHeroWatch: () -> Unit
                    when {
                        activeResume != null -> {
                            action = if (card.isSeries && resumeRef != null) {
                                HeroAction("watchSeasonEpisode", resumeRef.season, resumeRef.episode)
                            } else {
                                HeroAction("continueWatching")
                            }
                            onHeroWatch = actions.onResumeFile
                        }

                        seriesRow != null -> {
                            val ref = seriesRow.ref
                            action = if (seriesRow.available || bestRelease != null) {
                                if (card.isSeries) {
                                    HeroAction("watchSeasonEpisode", ref.season, ref.episode)
                                } else {
                                    HeroAction("continueWatching")
                                }
                            } else {
                                null
                            }
                            onHeroWatch = if (seriesRow.available) {
                                { actions.onPlayEpisode(seriesRow) }
                            } else {
                                { bestRelease?.let(actions.onWatch) }
                            }
                        }

                        bestRelease != null -> {
                            action = HeroAction("watch")
                            onHeroWatch = { actions.onWatch(bestRelease) }
                        }

                        else -> {
                            action = null
                            onHeroWatch = {}
                        }
                    }
                    TitleHero(
                        card = card,
                        action = action,
                        onWatch = onHeroWatch,
                        watching = adding.isNotEmpty(),
                        stopped = (if (activeResume != null) resumeRef else null) ?: seriesRow?.ref,
                    )
                }

                if (episodes.isSeries) {
                    item(key = "episodes") {
                        SeasonEpisodes(
                            episodes = episodes,
                            selectedSeason = model.selectedSeason,
                            onSeasonSelected = actions.onSeasonSelected,
                            onPlay = actions.onPlayEpisode,
                        )
                    }
                }

                // The torrent the library already holds: above the releases, because
                // it answers "do I have to add anything here?" before the list asks
                // the user to pick one. Collapsed to a single row by default.
                item(key = "torrent") {
                    TitleTorrentBlock(model.torrents, currentHash = model.currentTorrentHash)
                }

                if (model.facts.isNotEmpty() || model.people.isNotEmpty()) {
                    item(key = "reference") {
                        Column {
                            ReferenceRow(
                                facts = model.facts,
                                factsTitle = localizedText("titleAbout"),
                                people = model.people,
                                peopleTitle = localizedText("titleCast"),
                                peopleFooter = card.referenceFooter(),
                            )
                            if (!card.hasMetadata) {
                                Spacer(Modifier.size(6.dp))
                                CardHint(localizedText("titleNoMetadata"))
                            }
                        }
                    }
                }

                item(key = "releases-header") {
                    Column {
                        ReleaseSectionHeader(
                            title = localizedText("titleReleases"),
                            count = localizedText("titleReleasesCount", "count" to response.items.size),
                        )
                        Spacer(Modifier.size(8.dp))
                        ReleaseFiltersRow(
                            response = response,
                            hasSeasons = card.isSeries,
                            filters = filters,
                            onFilterChange = actions.onFilterChange,
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = localizedText("tmdbJackettQuery") + " " + releaseQuery.text,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                when {
                    model.loading -> item(key = "loading") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(localizedText("searching"), color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    model.error != null -> item(key = "error") {
                        Text(localizedText(model.error), color = MaterialTheme.colorScheme.error)
                    }

                    response.items.isEmpty() -> item(key = "empty") {
                        Text(
                            localizedText("tmdbNoReleases"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    else -> items(response.items, key = { it.key }) { result ->
                        ReleaseRow(
                            result = result,
                            evaluation = model.evaluations[result.key],
                            isBest = result.key == model.bestKey,
                            adding = result.torrentLink?.let { adding.contains(it) } == true,
                            onWatch = { actions.onWatch(result) },
                        )
                    }
                }

                model.notice?.let { key ->
                    item(key = "notice") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = localizedText(key),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = actions.onNoticeDismiss) { Text(localizedText("close")) }
                        }
                    }
                }
            }
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(listState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
            )
        }
    }
}

/** The director and IMDb lines under the cast, as the mockup shows them. */
private fun TitleCard.referenceFooter(): List<CardFact> = buildList {
    directors.firstOrNull()?.let { add(CardFact("director", it)) }
    imdbId?.let { add(CardFact("imdb", it)) }
}

/** The season/episode the resume note stopped at, when it named one. */
private fun TitleCard.ResumeFile.stoppedRef(): EpisodeRef? = season?.let { EpisodeRef(it, episode) }

/**
 * Filters of the release list.
 *
 * The season chip is shown only for a series: a film has no seasons, and an always
 * present empty filter row was what made the film version look unfinished.
 */
@Composable
private fun ReleaseFiltersRow(
    response: SearchResponse,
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
private fun pickBestRelease(
    items: List<SearchResult>,
    bestKey: String?,
    evaluations: Map<String, ReleaseEvaluation>,
): SearchResult? {
    if (items.isEmpty()) return null
    bestKey?.let { key -> items.firstOrNull { it.key == key }?.let { return it } }
    val scored = items.filter { it.key in evaluations }
    if (scored.isNotEmpty()) {
        return scored.maxByOrNull { evaluations.getValue(it.key).score } ?: items.first()
    }
    return items.first()
}

@Composable
private fun ReleaseRow(
    result: SearchResult,
    adding: Boolean,
    onWatch: () -> Unit,
    evaluation: ReleaseEvaluation? = null,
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
