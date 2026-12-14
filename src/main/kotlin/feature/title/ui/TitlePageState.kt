package com.github.korurg.feature.title.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.korurg.feature.episodes.domain.TitleCard
import com.github.korurg.feature.episodes.domain.TitleEpisodes
import com.github.korurg.feature.episodes.domain.TitleTarget
import com.github.korurg.feature.jackett.domain.SearchResponse
import com.github.korurg.feature.jackett.domain.SortOption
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
    var detailsLoading by mutableStateOf(false)
    var detailsError by mutableStateOf<MessageKey?>(null)

    /** The card as the UI reads it: never null while [target] is set. */
    var card by mutableStateOf<TitleCard?>(null)

    /** Series block; empty for a film and for a title with no episodes. */
    var episodes by mutableStateOf(TitleEpisodes.EMPTY)
    var selectedSeason by mutableStateOf<Int?>(null)

    /** Torrents the library holds for the title, newest first. */
    var torrents by mutableStateOf<List<TitleTorrent>>(emptyList())

    /** Releases found for the title, with the filters applied. */
    var response by mutableStateOf(SearchResponse())
    var releasesLoading by mutableStateOf(false)
    var searched by mutableStateOf(false)
    var releasesError by mutableStateOf<MessageKey?>(null)

    var category by mutableStateOf<String?>(null)
    var voice by mutableStateOf<String?>(null)
    var quality by mutableStateOf<VideoQuality?>(null)
    var season by mutableStateOf<Int?>(null)
    var sort by mutableStateOf(SortOption.PEERS)
    var descending by mutableStateOf(SortOption.PEERS.defaultDescending)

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
        releasesLoading = false
        searched = false
        releasesError = null
        season = null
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
