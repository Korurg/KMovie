package com.github.korurg.feature.title.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.jackett.domain.SearchResponse
import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.feature.recommendation.domain.ReleaseEvaluation
import com.github.korurg.feature.title.domain.TitleTorrent
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.ui.MessageKey

/**
 * State of the open title card, hoisted above the screen switcher.
 *
 * The card is a screen the user navigates away from and back into (Settings, the
 * torrents list), so everything it needs lives here: the entry point, the metadata
 * that answered, the compiled series block and the release list with its filters.
 * Keeping it out of the composable is also what lets the same card be opened from the
 * home rail and from a Jackett result.
 */
class TitlePageState {
    /** What the card was opened from; `null` closes the card. */
    var target by mutableStateOf<TitleTarget?>(null)

    /** Stored row of the open title; `null` until the database answered. */
    var storedTitleId by mutableStateOf<Long?>(null)

    /** Catalog details when TMDB answered; `null` is the normal Jackett-only case. */
    var details by mutableStateOf<TmdbTitleDetails?>(null)

    /** Details loading. */
    var detailsLoading by mutableStateOf(false)

    /** Details error. */
    var detailsError by mutableStateOf<MessageKey?>(null)

    /** The card as the UI reads it: never null while [target] is set. */
    var card by mutableStateOf<TitleCard?>(null)

    /** Series block; empty for a film and for a title with no episodes. */
    var episodes by mutableStateOf(TitleEpisodes.EMPTY)

    /** Selected season. */
    var selectedSeason by mutableStateOf<Int?>(null)

    /** Torrents the library holds for the title, newest first. */
    var torrents by mutableStateOf<List<TitleTorrent>>(emptyList())

    /** Releases found for the title, with the filters applied. */
    var response by mutableStateOf(SearchResponse())

    /** Season the current [response] was searched for; `null` for a film. */
    var responseSeason by mutableStateOf<Int?>(null)

    /** Releases loading. */
    var releasesLoading by mutableStateOf(false)

    /** Whether searched. */
    var searched by mutableStateOf(false)

    /** Releases error. */
    var releasesError by mutableStateOf<MessageKey?>(null)

    /** Category. */
    var category by mutableStateOf<String?>(null)

    /** Voice. */
    var voice by mutableStateOf<String?>(null)

    /** Quality. */
    var quality by mutableStateOf<VideoQuality?>(null)

    /** Season. */
    var season by mutableStateOf<Int?>(null)

    /** Sort. */
    var sort by mutableStateOf(SortOption.RECOMMENDED)

    /** Descending. */
    var descending by mutableStateOf(SortOption.RECOMMENDED.defaultDescending)

    /** True once the user picked a season (including "All"); auto-season must not override it. */
    var seasonFilterPinned by mutableStateOf(false)

    /** True once the user picked a season in the episode list; upNext must not override it. */
    var seasonListPinned by mutableStateOf(false)

    /** Release evaluations of [response], keyed by [SearchResult.key]. */
    var evaluations by mutableStateOf<Map<String, ReleaseEvaluation>>(emptyMap())

    /** Best key. */
    var bestKey by mutableStateOf<String?>(null)

    /** Bumped after a studio rating changes, so the cached page is ranked again. */
    var rankingRevision by mutableIntStateOf(0)

    /** File id of the resume note, once TorrServer answered; `0` before that. */
    var resumeFileIndex by mutableStateOf(0)

    /** Incremented by the refresh button: the next search must bypass the cache. */
    var refreshGeneration by mutableStateOf(0)

    /** Last user-visible outcome of Watch or of a failed playback. */
    var notice by mutableStateOf<MessageKey?>(null)

    /** Clears everything but the filters, which belong to the user's habit. */
    fun reset() {
        target = null
        storedTitleId = null
        details = null
        detailsError = null
        detailsLoading = false
        card = null
        episodes = TitleEpisodes.EMPTY
        selectedSeason = null
        torrents = emptyList()
        response = SearchResponse()
        responseSeason = null
        evaluations = emptyMap()
        bestKey = null
        releasesLoading = false
        searched = false
        releasesError = null
        season = null
        seasonFilterPinned = false
        seasonListPinned = false
        rankingRevision = 0
        // A resume note and a notice belong to the card that is closing: leaving them
        // would make the next title open with the previous one's file id and message.
        resumeFileIndex = 0
        notice = null
    }

    fun open(next: TitleTarget) {
        reset()
        target = next
    }
}
