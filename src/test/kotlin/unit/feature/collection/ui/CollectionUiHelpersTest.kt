package com.github.korurg.unit.feature.collection.ui

import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.feature.collection.domain.CollectionTitleRef
import com.github.korurg.feature.collection.ui.CollectionItemUiState
import com.github.korurg.feature.collection.ui.CollectionViewMode
import com.github.korurg.feature.collection.ui.defaultCollectionViewMode
import com.github.korurg.feature.collection.ui.labelKey
import com.github.korurg.feature.collection.ui.mapper.toTitleRef
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus
import kotlin.test.Test
import kotlin.test.assertEquals

/** Defaults and label mapping used by the collection screen tabs and view toggle. */
class CollectionUiHelpersTest {

    @Test
    fun `default view modes match every section`() {
        assertEquals(CollectionViewMode.LIST, defaultCollectionViewMode(CollectionSection.WATCHING))
        assertEquals(CollectionViewMode.GRID, defaultCollectionViewMode(CollectionSection.WATCHED))
        assertEquals(CollectionViewMode.GRID, defaultCollectionViewMode(CollectionSection.AWAITING))
        assertEquals(CollectionViewMode.GRID, defaultCollectionViewMode(CollectionSection.PLANNED))
        assertEquals(CollectionViewMode.LIST, defaultCollectionViewMode(CollectionSection.DROPPED))
        assertEquals(CollectionViewMode.LIST, defaultCollectionViewMode(CollectionSection.POSTPONED))
        assertEquals(CollectionViewMode.GRID, defaultCollectionViewMode(CollectionSection.FAVORITE))
    }

    @Test
    fun `section labels use status labels and the favourite label`() {
        assertEquals("collectionStatusWatching", CollectionSection.WATCHING.labelKey())
        assertEquals("collectionStatusWatched", CollectionSection.WATCHED.labelKey())
        assertEquals("collectionStatusAwaiting", CollectionSection.AWAITING.labelKey())
        assertEquals("collectionStatusPlanned", CollectionSection.PLANNED.labelKey())
        assertEquals("collectionStatusDropped", CollectionSection.DROPPED.labelKey())
        assertEquals("collectionStatusPostponed", CollectionSection.POSTPONED.labelKey())
        assertEquals("collectionFavorite", CollectionSection.FAVORITE.labelKey())
    }

    @Test
    fun `title ref keeps the tmdb id or falls back to release`() {
        val linked = CollectionItemUiState(
            titleId = 1,
            name = "Show",
            mediaType = MediaType.TV,
            tmdbId = 42,
            releaseYear = 2024,
            posterPath = null,
            status = TitleStatus.WATCHING,
            favorite = false,
            watchedEpisodes = 0,
            totalEpisodes = 0,
            lastSeasonNumber = null,
            lastEpisodeNumber = null,
            positionSeconds = 0,
            durationSeconds = 0,
            watchCount = 0,
            lastActivityAt = 0,
            hasHistory = false,
            resumeFinished = false,
        )

        assertEquals(
            CollectionTitleRef(tmdbId = 42, name = "Show", releaseYear = 2024, mediaType = MediaType.TV),
            linked.toTitleRef(),
        )
        assertEquals(
            CollectionTitleRef(tmdbId = null, name = "Show", releaseYear = 2024, mediaType = MediaType.TV),
            linked.copy(tmdbId = null).toTitleRef(),
        )
    }
}
