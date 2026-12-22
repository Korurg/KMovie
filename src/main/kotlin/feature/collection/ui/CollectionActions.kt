package com.github.korurg.feature.collection.ui

import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.feature.collection.domain.CollectionSort

/** Callbacks of the collection screen. */
internal data class CollectionActions(
    val onSectionSelected: (CollectionSection) -> Unit,
    val onQueryChanged: (String) -> Unit,
    val onSortChanged: (CollectionSort) -> Unit,
    val onViewModeToggle: () -> Unit,
    val onRetry: () -> Unit,
    val onLoadMore: () -> Unit,
    val onOpenTitle: (CollectionItemUiState) -> Unit,
    val onContinue: (CollectionItemUiState) -> Unit,
    val onWatchFromStart: (CollectionItemUiState) -> Unit,
    val onRemoveHistory: (CollectionItemUiState) -> Unit,
    val onNoticeDismissed: () -> Unit,
    val onRemoveDismissed: () -> Unit,
    val onRemoveConfirmed: () -> Unit,
)
