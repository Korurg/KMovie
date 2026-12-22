package com.github.korurg.feature.collection.ui

import com.github.korurg.feature.collection.domain.CollectionSection

/** How a collection section shows its items. */
internal enum class CollectionViewMode {
    /** List with details and progress. */
    LIST,

    /** Poster grid. */
    GRID,
}

/** Default view mode of [section] before the user toggles it. */
internal fun defaultCollectionViewMode(section: CollectionSection): CollectionViewMode = when (section) {
    CollectionSection.WATCHING,
    CollectionSection.DROPPED,
    CollectionSection.POSTPONED,
    -> CollectionViewMode.LIST

    CollectionSection.WATCHED,
    CollectionSection.AWAITING,
    CollectionSection.PLANNED,
    CollectionSection.FAVORITE,
    -> CollectionViewMode.GRID
}

/** Default view modes of every collection section. */
internal fun defaultCollectionViewModes(): Map<CollectionSection, CollectionViewMode> =
    CollectionSection.entries.associateWith(::defaultCollectionViewMode)
