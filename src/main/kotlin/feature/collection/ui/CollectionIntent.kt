package com.github.korurg.feature.collection.ui

/** User actions of the collection screen that are not plain filter changes. */
internal sealed interface CollectionIntent {
    /** Continue watching the item's latest history file. */
    data class Continue(val item: CollectionItemUiState) : CollectionIntent

    /** Play the item's latest history file from zero. */
    data class WatchFromStart(val item: CollectionItemUiState) : CollectionIntent

    /** Ask for confirmation to delete the item's history. */
    data class RemoveRequested(val item: CollectionItemUiState) : CollectionIntent

    /** Dismiss the deletion confirmation. */
    data object RemoveDismissed : CollectionIntent

    /** Confirm deletion of the pending item's history. */
    data object RemoveConfirmed : CollectionIntent

    /** Dismiss the current notice. */
    data object NoticeDismissed : CollectionIntent

    /** Retry loading the selected section. */
    data object Retry : CollectionIntent
}
