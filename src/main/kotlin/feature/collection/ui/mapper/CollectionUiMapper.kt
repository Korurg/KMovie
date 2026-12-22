package com.github.korurg.feature.collection.ui.mapper

import com.github.korurg.feature.collection.domain.CollectionItem
import com.github.korurg.feature.collection.domain.CollectionPlayOutcome
import com.github.korurg.feature.collection.domain.CollectionQuery
import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.feature.collection.domain.CollectionTitleRef
import com.github.korurg.feature.collection.ui.CollectionItemUiState
import com.github.korurg.feature.collection.ui.CollectionUiState
import com.github.korurg.feature.collection.ui.CollectionViewMode
import com.github.korurg.feature.collection.ui.defaultCollectionViewMode
import com.github.korurg.shared.i18n.MessageKey

/** Maps a collection domain item to its screen model. */
internal fun CollectionItem.toUiState(): CollectionItemUiState = CollectionItemUiState(
    titleId = titleId,
    name = name,
    mediaType = mediaType,
    tmdbId = tmdbId,
    releaseYear = releaseYear,
    posterPath = posterPath,
    status = status,
    favorite = favorite,
    watchedEpisodes = watchedEpisodes,
    totalEpisodes = totalEpisodes,
    lastSeasonNumber = lastSeasonNumber,
    lastEpisodeNumber = lastEpisodeNumber,
    positionSeconds = positionSeconds,
    durationSeconds = durationSeconds,
    watchCount = watchCount,
    lastActivityAt = lastActivityAt,
    hasHistory = resumeTorrentHash != null,
    resumeFinished = resumeFinished,
)

/** Maps an item to what the shell needs to open its title card. */
internal fun CollectionItemUiState.toTitleRef(): CollectionTitleRef = CollectionTitleRef(
    tmdbId = tmdbId,
    name = name,
    releaseYear = releaseYear,
    mediaType = mediaType,
)

/** Builds the service query for the current screen state and paging offset. */
internal fun CollectionUiState.toQuery(offset: Int): CollectionQuery = CollectionQuery(
    section = section,
    query = query,
    sort = sort,
    offset = offset,
)

/** Maps a playback outcome to the notice shown on the collection screen. */
internal fun CollectionPlayOutcome.toMessageKey(): MessageKey? = when (this) {
    CollectionPlayOutcome.STARTED -> null
    CollectionPlayOutcome.UNAVAILABLE -> MessageKey.TORRSERVER_UNAVAILABLE
    CollectionPlayOutcome.NO_HISTORY -> MessageKey.COLLECTION_PLAYBACK_NO_HISTORY
    CollectionPlayOutcome.FAILED -> MessageKey.COLLECTION_PLAYBACK_FAILED
}

/** View mode of [section], falling back to its default when absent. */
internal fun CollectionUiState.viewModeOf(section: CollectionSection): CollectionViewMode =
    viewModes[section] ?: defaultCollectionViewMode(section)
