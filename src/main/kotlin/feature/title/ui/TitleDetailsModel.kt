package com.github.korurg.feature.title.ui

import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleFact
import com.github.korurg.feature.title.domain.TitleReleaseQuery
import com.github.korurg.feature.title.domain.TitleReleaseResponse
import com.github.korurg.feature.title.domain.TitleTorrent
import com.github.korurg.feature.title.domain.facts
import com.github.korurg.shared.episode.EpisodeRef
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.ranking.ReleaseEvaluation
import com.github.korurg.shared.status.TitleStatus

/** Everything the title card renders, as one object: one source, not a dozen parameters. */
data class TitleDetailsModel(
    /** Card. */
    val card: TitleCardModel,
    /** Episodes. */
    val episodes: TitleEpisodesModel,
    /** Selected season. */
    val selectedSeason: Int?,
    /** What pressing play on each episode row does. */
    val playActions: Map<EpisodeRef, EpisodePlayAction> = emptyMap(),
    /** Torrents. */
    val torrents: List<TitleTorrent> = emptyList(),
    /** Hash of the torrent the card is associated with: its resume file, else the newest. */
    val currentTorrentHash: String? = null,
    /** Release query. */
    val releaseQuery: TitleReleaseQuery,
    /** Response. */
    val response: TitleReleaseResponse,
    /** Response season. */
    val responseSeason: Int? = null,
    /** Evaluations. */
    val evaluations: Map<String, ReleaseEvaluation> = emptyMap(),
    /** Best key. */
    val bestKey: String? = null,
    /** Whether loading. */
    val loading: Boolean,
    /** Error. */
    val error: MessageKey?,
    /** Notice. */
    val notice: MessageKey?,
    /** Facts. */
    val facts: List<TitleFact> = emptyList(),
    /** People. */
    val people: List<PersonRow> = emptyList(),
    /** Filters. */
    val filters: ReleaseFilters = ReleaseFilters(),
    /** Collection status of the title; `null` when none is set. */
    val status: TitleStatus? = null,
    /** Whether the title is marked as favourite. */
    val favorite: Boolean = false,
) {
    companion object {
        /** Projects the immutable screen state into the rendering model; `null` before the card exists. */
        fun from(state: TitleUiState): TitleDetailsModel? {
            val card = state.card ?: return null
            val playActions = state.episodes.seasons
                .flatMap { it.episodes }
                .associate { row -> row.ref to state.episodePlayAction(row) }
            return TitleDetailsModel(
                card = card,
                episodes = state.episodes,
                selectedSeason = state.selectedSeason,
                playActions = playActions,
                torrents = state.torrents,
                currentTorrentHash = card.resumeFile?.torrentHash,
                releaseQuery = state.releaseQuery ?: TitleReleaseQuery("", null),
                response = state.response,
                responseSeason = state.responseSeason,
                evaluations = state.evaluations,
                bestKey = state.bestKey,
                loading = state.releasesLoading,
                error = state.releasesError,
                notice = state.notice,
                facts = card.facts(),
                people = card.cast.map { PersonRow(it.name, it.role) } +
                    card.directors.map { PersonRow(it, null) },
                filters = ReleaseFilters(
                    category = state.category,
                    voice = state.voice,
                    quality = state.quality,
                    season = state.season,
                    sort = state.sort,
                    descending = state.descending,
                ),
                status = state.status,
                favorite = state.favorite,
            )
        }
    }
}
