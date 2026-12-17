package com.github.korurg.feature.title.ui

import com.github.korurg.feature.episodes.domain.CardFact
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.feature.jackett.domain.SearchResponse
import com.github.korurg.feature.recommendation.domain.ReleaseEvaluation
import com.github.korurg.feature.title.domain.TitleTorrent
import com.github.korurg.feature.tmdb.ReleaseQuery
import com.github.korurg.ui.MessageKey

/** Everything the title card renders, as one object: one source, not a dozen parameters. */
data class TitleDetailsModel(
    /** Card. */
    val card: TitleCard,
    /** Episodes. */
    val episodes: TitleEpisodes,
    /** Selected season. */
    val selectedSeason: Int?,
    /** Torrents. */
    val torrents: List<TitleTorrent> = emptyList(),
    /** Hash of the torrent the card is associated with: its resume file, else the newest. */
    val currentTorrentHash: String? = null,
    /** Release query. */
    val releaseQuery: ReleaseQuery,
    /** Response. */
    val response: SearchResponse,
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
    val facts: List<CardFact> = emptyList(),
    /** People. */
    val people: List<PersonRow> = emptyList(),
    /** Filters. */
    val filters: ReleaseFilters = ReleaseFilters(),
)
