package com.github.korurg.feature.title.ui

import com.github.korurg.feature.title.domain.TitleCardModel
import com.github.korurg.feature.title.domain.TitleEpisodesModel
import com.github.korurg.feature.title.domain.TitleLoadError
import com.github.korurg.feature.title.domain.TitleSearchError
import com.github.korurg.shared.i18n.MessageKey

/** Resets the card while keeping the user's release filter habits. */
internal fun TitleUiState.resetPreservingFilters(): TitleUiState = TitleUiState(
    category = category,
    voice = voice,
    quality = quality,
    sort = sort,
    descending = descending,
    adding = adding,
)

/** Applies a new episodes block and the automatic season selection it drives. */
internal fun TitleUiState.withEpisodes(next: TitleEpisodesModel, card: TitleCardModel?): TitleUiState {
    val upNext = next.upNext
    return copy(
        episodes = next,
        season = if (upNext != null && !seasonFilterPinned && !seasonListPinned) upNext.ref.season else season,
        selectedSeason = if (seasonListPinned) {
            selectedSeason
        } else {
            upNext?.ref?.season
                ?: card?.resumeFile?.season
                ?: next.continueWatching?.ref?.season
                ?: next.seasons.firstOrNull()?.season
        },
    )
}

/** Maps a card loading failure to the message the screen shows. */
internal fun TitleLoadError.toMessageKey(): MessageKey = when (this) {
    TitleLoadError.TMDB_UNREACHABLE -> MessageKey.TMDB_UNREACHABLE
    TitleLoadError.TMDB_DETAILS_FAILED -> MessageKey.TMDB_DETAILS_FAILED
}

/** Maps a release search failure to the message the screen shows. */
internal fun TitleSearchError.toMessageKey(): MessageKey = when (this) {
    TitleSearchError.CONFIGURE_JACKETT -> MessageKey.SEARCH_CONFIGURE_JACKETT
    TitleSearchError.JACKETT_UNAVAILABLE -> MessageKey.SEARCH_JACKETT_UNAVAILABLE
    TitleSearchError.FAILED -> MessageKey.SEARCH_FAILED
}
