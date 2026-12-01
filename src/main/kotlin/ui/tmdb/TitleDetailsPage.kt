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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.episodes.domain.CardFact
import com.github.korurg.feature.episodes.domain.EpisodeRow
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.jackett.domain.SearchResponse
import com.github.korurg.jackett.domain.SearchResult
import com.github.korurg.tmdb.ReleaseQuery
import com.github.korurg.ui.localizedText
import com.github.korurg.ui.search.FilterRow
import com.github.korurg.ui.search.SeasonChips
import com.github.korurg.ui.search.SortChips
import com.github.korurg.ui.search.VoiceChips
import com.github.korurg.ui.search.CategoryChips
import com.github.korurg.ui.search.QualityChips
import com.github.korurg.jackett.domain.SortOption
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.torrserver.TorrentAddService
import com.github.korurg.torrserver.domain.AddTorrentResult
import com.github.korurg.vlc.PlaybackService
import com.github.korurg.vlc.domain.PlaybackRequest
import org.koin.compose.koinInject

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
    card: TitleCard,
    episodes: TitleEpisodes,
    selectedSeason: Int?,
    onSeasonSelected: (Int) -> Unit,
    onPlayEpisode: (EpisodeRow) -> Unit,
    /** Torrents the library holds for the title, newest first. */
    torrents: List<com.github.korurg.feature.title.domain.TitleTorrent> = emptyList(),
    /** Hash of the torrent the card is associated with: its resume file, else the newest. */
    currentTorrentHash: String? = null,
    releaseQuery: ReleaseQuery,
    response: SearchResponse,
    loading: Boolean,
    error: String?,
    notice: String?,
    onNoticeDismiss: () -> Unit,
    facts: List<CardFact>,
    people: List<PersonRow>,
    category: String?,
    voice: String?,
    quality: VideoQuality?,
    season: Int?,
    sort: SortOption,
    descending: Boolean,
    onCategory: (String?) -> Unit,
    onVoice: (String?) -> Unit,
    onQuality: (VideoQuality?) -> Unit,
    onSeason: (Int?) -> Unit,
    onSort: (SortOption) -> Unit,
    onWatch: (SearchResult) -> Unit,
    /** Continues the file the card was opened from, when it was opened from one. */
    onResumeFile: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    addService: TorrentAddService = koinInject(),
) {
    val adding by addService.inProgress.collectAsState()
    val listState = rememberLazyListState()

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = localizedText("back"))
            }
            Text(card.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onRefresh) {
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
                    // the card was opened from, else the next episode of the series,
                    // else the first found release. A title with none of the three has
                    // no button at all.
                    val resumeFile = card.resumeFile
                    val next = episodes.continueWatching
                    TitleHero(
                        card = card,
                        action = when {
                            resumeFile != null -> HeroAction("continueWatching")
                            next != null -> HeroAction("continueWatching")
                            response.items.isNotEmpty() -> HeroAction("watch")
                            else -> null
                        },
                        onWatch = {
                            when {
                                resumeFile != null -> onResumeFile()
                                next != null -> onPlayEpisode(next)
                                else -> response.items.firstOrNull()?.let(onWatch)
                            }
                        },
                        watching = adding.isNotEmpty(),
                        stopped = resumeFile?.stoppedRef() ?: next?.ref,
                    )
                }

                if (episodes.isSeries) {
                    item(key = "episodes") {
                        SeasonEpisodes(
                            episodes = episodes,
                            selectedSeason = selectedSeason,
                            onSeasonSelected = onSeasonSelected,
                            onPlay = onPlayEpisode,
                        )
                    }
                }

                // The torrent the library already holds: above the releases, because
                // it answers "do I have to add anything here?" before the list asks
                // the user to pick one. Collapsed to a single row by default.
                item(key = "torrent") {
                    TitleTorrentBlock(torrents, currentHash = currentTorrentHash)
                }

                if (facts.isNotEmpty() || people.isNotEmpty()) {
                    item(key = "reference") {
                        Column {
                            ReferenceRow(
                                facts = facts,
                                factsTitle = localizedText("titleAbout"),
                                people = people,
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
                            count = localizedText("titleReleasesCount")
                                .replace("{count}", response.items.size.toString()),
                        )
                        Spacer(Modifier.size(8.dp))
                        ReleaseFilters(
                            response = response,
                            hasSeasons = card.isSeries,
                            category = category,
                            voice = voice,
                            quality = quality,
                            season = season,
                            sort = sort,
                            descending = descending,
                            onCategory = onCategory,
                            onVoice = onVoice,
                            onQuality = onQuality,
                            onSeason = onSeason,
                            onSort = onSort,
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
                    loading -> item(key = "loading") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(localizedText("searching"), color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    error != null -> item(key = "error") {
                        Text(localizedText(error), color = MaterialTheme.colorScheme.error)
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
                            adding = result.torrentLink?.let { adding.contains(it) } == true,
                            onWatch = { onWatch(result) },
                        )
                    }
                }

                notice?.let { key ->
                    item(key = "notice") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = localizedText(key),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onNoticeDismiss) { Text(localizedText("close")) }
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

/**
 * Filters of the release list.
 *
 * The season chip is shown only for a series: a film has no seasons, and an always
 * present empty filter row was what made the film version look unfinished.
 */
/** The director and IMDb lines under the cast, as the mockup shows them. */
private fun com.github.korurg.feature.episodes.domain.TitleCard.referenceFooter():
    List<com.github.korurg.feature.episodes.domain.CardFact> = buildList {
    directors.firstOrNull()?.let { add(com.github.korurg.feature.episodes.domain.CardFact("director", it)) }
    imdbId?.let { add(com.github.korurg.feature.episodes.domain.CardFact("imdb", it)) }
}

/** The season/episode the resume note stopped at, when it named one. */
private fun com.github.korurg.feature.episodes.domain.TitleCard.ResumeFile.stoppedRef():
    com.github.korurg.feature.episodes.domain.EpisodeRef? =
    season?.let { com.github.korurg.feature.episodes.domain.EpisodeRef(it, episode) }

@Composable
private fun ReleaseFilters(
    response: SearchResponse,
    hasSeasons: Boolean,
    category: String?,
    voice: String?,
    quality: VideoQuality?,
    season: Int?,
    sort: SortOption,
    descending: Boolean,
    onCategory: (String?) -> Unit,
    onVoice: (String?) -> Unit,
    onQuality: (VideoQuality?) -> Unit,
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
        if (hasSeasons && response.seasons.any { it.value > 0 }) {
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

/** One release: its name on a full-width line, size and peers on the right. */
@Composable
private fun ReleaseRow(
    result: SearchResult,
    adding: Boolean,
    onWatch: () -> Unit,
) {
    Surface(
        color = Color(0xFF243342),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = result.title ?: localizedText("untitled"),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(com.github.korurg.ui.formatSize(result.size ?: 0))
                        result.tracker?.let { append(" · ").append(it) }
                        result.seeders?.let { append(" · ▲ ").append(it) }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

/** Playback of a release, shared by the hero and the list. */
suspend fun playRelease(
    addService: TorrentAddService,
    playService: PlaybackService,
    result: SearchResult,
    onNotice: (String) -> Unit,
): Unit = when (val outcome = addService.addAndResolve(result)) {
    is AddTorrentResult.Ready -> playService.play(
        PlaybackRequest(
            torrentHash = outcome.status.hash,
            filePath = outcome.video.path,
            fileIndex = outcome.video.id,
            fallbackFile = outcome.video,
        )
    )

    is AddTorrentResult.NoVideo -> onNotice("torrentAddedNoVideo")
    is AddTorrentResult.Failed -> onNotice(outcome.messageKey)
}
