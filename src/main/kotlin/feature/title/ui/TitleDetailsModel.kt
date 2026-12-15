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
    val card: TitleCard,
    val episodes: TitleEpisodes,
    val selectedSeason: Int?,
    val torrents: List<TitleTorrent> = emptyList(),
    /** Hash of the torrent the card is associated with: its resume file, else the newest. */
    val currentTorrentHash: String? = null,
    val releaseQuery: ReleaseQuery,
    val response: SearchResponse,
    val responseSeason: Int? = null,
    val evaluations: Map<String, ReleaseEvaluation> = emptyMap(),
    val bestKey: String? = null,
    val loading: Boolean,
    val error: MessageKey?,
    val notice: MessageKey?,
    val facts: List<CardFact> = emptyList(),
    val people: List<PersonRow> = emptyList(),
    val filters: ReleaseFilters = ReleaseFilters(),
)
