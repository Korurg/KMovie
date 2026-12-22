package com.github.korurg.feature.collection.ui

import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.feature.collection.domain.CollectionSort
import com.github.korurg.shared.i18n.MessageKey

/** Immutable snapshot of everything the collection screen renders. */
internal data class CollectionUiState(
    /** Currently selected section. */
    val section: CollectionSection = CollectionSection.WATCHING,
    /** Loaded items of the selected section. */
    val items: List<CollectionItemUiState> = emptyList(),
    /** Total items in every section. */
    val counts: Map<CollectionSection, Int> = emptyMap(),
    /** Items matching the current section and search before paging. */
    val total: Int = 0,
    /** Whether another page exists. */
    val hasMore: Boolean = false,
    /** Search text. */
    val query: String = "",
    /** Date order of the selected section. */
    val sort: CollectionSort = CollectionSort.NEWEST,
    /** View mode chosen for each section. */
    val viewModes: Map<CollectionSection, CollectionViewMode> = defaultCollectionViewModes(),
    /** Whether the first page is loading. */
    val loading: Boolean = false,
    /** Whether the next page is loading. */
    val loadingMore: Boolean = false,
    /** Load error of the first page. */
    val error: MessageKey? = null,
    /** Pending notice shown to the user. */
    val notice: MessageKey? = null,
    /** Whether TorrServer is running and playback can start. */
    val playbackAvailable: Boolean = false,
    /** Item awaiting history deletion confirmation. */
    val pendingRemoval: CollectionItemUiState? = null,
)
