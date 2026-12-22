package com.github.korurg.unit.feature.collection.ui

import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.feature.collection.ui.CollectionViewMode
import com.github.korurg.feature.collection.ui.defaultCollectionViewMode
import com.github.korurg.feature.collection.ui.labelKey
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
}
