package com.github.korurg.feature.title.ui

import com.github.korurg.feature.title.domain.TitleEpisodeRow
import com.github.korurg.feature.title.domain.pickEpisodeRelease

/**
 * Resolves what a play click on [row] should start.
 *
 * A downloaded episode always plays its own file. An episode without one falls back
 * to the best suitable release of the current search response, unless the response
 * is not ready, failed, or is filtered to another season.
 */
fun TitleUiState.episodePlayAction(row: TitleEpisodeRow): EpisodePlayAction = when {
    row.available -> EpisodePlayAction.File

    row.ref.episode == null -> EpisodePlayAction.Unavailable(EpisodePlayBlock.NO_EPISODE)

    releasesLoading || (!searched && releasesError == null) ->
        EpisodePlayAction.Unavailable(EpisodePlayBlock.LOADING)

    releasesError != null -> EpisodePlayAction.Unavailable(EpisodePlayBlock.SEARCH_FAILED)

    season != null && season != row.ref.season ->
        EpisodePlayAction.Unavailable(EpisodePlayBlock.SEASON_FILTERED)

    else -> {
        val release = pickEpisodeRelease(
            items = response.items,
            bestKey = bestKey,
            evaluations = evaluations,
            ref = row.ref,
        )
        if (release == null) {
            EpisodePlayAction.Unavailable(EpisodePlayBlock.NO_RELEASE)
        } else {
            EpisodePlayAction.Release(release)
        }
    }
}
