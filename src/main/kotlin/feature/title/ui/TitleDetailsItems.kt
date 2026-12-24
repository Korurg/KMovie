package com.github.korurg.feature.title.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.pickBestRelease
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.ui.i18n.localizedText

internal fun LazyListScope.heroItem(model: TitleDetailsModel, actions: TitleDetailsActions, adding: Set<String>) {
    item(key = "hero") {
        val hero = resolveHero(model, actions)
        TitleHero(
            card = model.card,
            hero = hero,
            watching = adding.isNotEmpty(),
            statusBar = {
                TitleStatusBar(
                    status = model.status,
                    favorite = model.favorite,
                    onStatusSelected = actions.onStatusSelected,
                    onFavoriteToggle = actions.onFavoriteToggle,
                )
            },
        )
    }
}

internal fun LazyListScope.episodesItem(model: TitleDetailsModel, actions: TitleDetailsActions) {
    if (model.episodes.isSeries) {
        item(key = "episodes") {
            SeasonEpisodes(
                episodes = model.episodes,
                selectedSeason = model.selectedSeason,
                onSeasonSelected = actions.onSeasonSelected,
                onPlay = actions.onPlayEpisode,
            )
        }
    }
}

internal fun LazyListScope.referenceItem(model: TitleDetailsModel) {
    if (model.facts.isNotEmpty() || model.people.isNotEmpty()) {
        item(key = "reference") {
            Column {
                ReferenceRow(
                    facts = model.facts,
                    people = model.people,
                    peopleFooter = model.card.referenceFooter(),
                )
                if (!model.card.hasMetadata) {
                    Spacer(Modifier.size(6.dp))
                    CardHint(localizedText("titleNoMetadata"))
                }
            }
        }
    }
}

internal fun LazyListScope.releasesHeaderItem(model: TitleDetailsModel, actions: TitleDetailsActions) {
    item(key = "releases-header") {
        Column {
            ReleaseSectionHeader(
                title = localizedText("titleReleases"),
                count = localizedText("titleReleasesCount", "count" to model.response.items.size),
            )
            Spacer(Modifier.size(8.dp))
            ReleaseFiltersRow(
                response = model.response,
                hasSeasons = model.card.isSeries,
                filters = model.filters,
                onFilterChange = actions.onFilterChange,
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = localizedText("tmdbJackettQuery") + " " + model.releaseQuery.text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

internal fun LazyListScope.releaseListItems(
    model: TitleDetailsModel,
    actions: TitleDetailsActions,
    adding: Set<String>,
) {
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

        model.response.items.isEmpty() -> item(key = "empty") {
            Text(
                localizedText("tmdbNoReleases"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> items(model.response.items, key = { it.key }) { result ->
            ReleaseRow(
                result = result,
                evaluation = model.evaluations[result.key],
                isBest = result.key == model.bestKey,
                adding = result.torrentLink?.let { adding.contains(it) } == true,
                onWatch = { actions.onWatch(result) },
            )
        }
    }
}

internal fun LazyListScope.noticeItem(model: TitleDetailsModel, actions: TitleDetailsActions) {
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

private fun resolveHero(model: TitleDetailsModel, actions: TitleDetailsActions): HeroChoice {
    val card = model.card
    val episodes = model.episodes
    val resumeFile = card.resumeFile
    val resumeRef = resumeFile?.stoppedRef()
    val resumeRow = findResumeRow(episodes, resumeFile, resumeRef)
    val activeResume = resumeFile?.takeIf { resumeRow?.progress?.watchedToEnd != true }
    val next = episodes.upNext
    val seriesRow = next ?: episodes.continueWatching
    val targetSeason = next?.ref?.season
    val bestRelease = bestHeroRelease(model, targetSeason)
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
    val stopped = (if (activeResume != null) resumeRef else null) ?: seriesRow?.ref
    return HeroChoice(action, onHeroWatch, stopped)
}

private fun findResumeRow(
    episodes: TitleEpisodesModel,
    resumeFile: TitleCardModel.ResumeFile?,
    resumeRef: EpisodeRef?,
): TitleEpisodeRow? = resumeFile?.let { file ->
    episodes.seasons.asSequence()
        .flatMap { it.episodes.asSequence() }
        .firstOrNull { row ->
            (resumeRef != null && row.ref == resumeRef) ||
                row.filePath == file.filePath ||
                row.fileName == file.fileName
        }
}

private fun bestHeroRelease(model: TitleDetailsModel, targetSeason: Int?): SearchResult? {
    val seasonFilterMatches = targetSeason == null ||
        model.filters.season == null ||
        model.filters.season == targetSeason
    val releasesReady = !model.loading &&
        seasonFilterMatches &&
        (targetSeason == null || model.responseSeason == targetSeason)
    if (!releasesReady) return null
    val candidates = if (targetSeason != null) {
        model.response.items.filter { it.seasons.isEmpty() || targetSeason in it.seasons }
    } else {
        model.response.items
    }
    return pickBestRelease(candidates, model.bestKey, model.evaluations)
}
