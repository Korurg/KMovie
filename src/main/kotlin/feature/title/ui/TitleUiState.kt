package com.github.korurg.feature.title.ui

import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleOpenTarget
import com.github.korurg.feature.title.domain.TitleReleaseEvaluation
import com.github.korurg.feature.title.domain.TitleReleaseQuery
import com.github.korurg.feature.title.domain.TitleReleaseResponse
import com.github.korurg.feature.title.domain.TitleSort
import com.github.korurg.feature.title.domain.TitleTorrent
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.status.TitleStatus
import com.github.korurg.shared.video.VideoQuality

/** Immutable snapshot of the open title card. */
data class TitleUiState(
    /** What the card was opened from; `null` closes the card. */
    val target: TitleOpenTarget? = null,
    /** Stored row of the open title; `null` until the database answered. */
    val storedTitleId: Long? = null,
    /** Catalog details loading. */
    val detailsLoading: Boolean = false,
    /** Catalog details error. */
    val detailsError: MessageKey? = null,
    /** The card as the UI reads it; `null` until loaded. */
    val card: TitleCardModel? = null,
    /** Series block; empty for a film and for a title with no episodes. */
    val episodes: TitleEpisodesModel = TitleEpisodesModel.EMPTY,
    /** Selected season. */
    val selectedSeason: Int? = null,
    /** Torrents the library holds for the title, newest first. */
    val torrents: List<TitleTorrent> = emptyList(),
    /** Query the release list is searched for. */
    val releaseQuery: TitleReleaseQuery? = null,
    /** Releases found for the title, with the filters applied. */
    val response: TitleReleaseResponse = TitleReleaseResponse(),
    /** Season the current response was searched for; `null` for a film. */
    val responseSeason: Int? = null,
    /** Releases loading. */
    val releasesLoading: Boolean = false,
    /** Whether searched. */
    val searched: Boolean = false,
    /** Releases error. */
    val releasesError: MessageKey? = null,
    /** Category filter. */
    val category: String? = null,
    /** Voice filter. */
    val voice: String? = null,
    /** Quality filter. */
    val quality: VideoQuality? = null,
    /** Season filter. */
    val season: Int? = null,
    /** Sort. */
    val sort: TitleSort = TitleSort.RECOMMENDED,
    /** Whether descending. */
    val descending: Boolean = TitleSort.RECOMMENDED.defaultDescending,
    /** True once the user picked a season filter (including "All"). */
    val seasonFilterPinned: Boolean = false,
    /** True once the user picked a season in the episode list. */
    val seasonListPinned: Boolean = false,
    /** Release evaluations of the response, keyed by release key. */
    val evaluations: Map<String, TitleReleaseEvaluation> = emptyMap(),
    /** Best key. */
    val bestKey: String? = null,
    /** Bumped after a studio rating changes, so the page is ranked again. */
    val rankingRevision: Int = 0,
    /** Collection status of the title; `null` when none is set. */
    val status: TitleStatus? = null,
    /** Whether the title is marked as favourite. */
    val favorite: Boolean = false,
    /** File id of the resume note, once TorrServer answered; `0` before that. */
    val resumeFileIndex: Int = 0,
    /** Incremented by the refresh button: the next search must bypass the cache. */
    val refreshGeneration: Int = 0,
    /** Last user-visible outcome of Watch or of a failed playback. */
    val notice: MessageKey? = null,
    /** Torrent links that are being added right now; the Watch buttons stay disabled. */
    val adding: Set<String> = emptySet(),
    /** Dubbing options waiting for the user's pick; `null` when no dialog is open. */
    val pendingAudio: List<AudioOption>? = null,
)
