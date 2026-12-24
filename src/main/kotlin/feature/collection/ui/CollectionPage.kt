package com.github.korurg.feature.collection.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.feature.collection.domain.CollectionSort
import com.github.korurg.feature.collection.domain.CollectionTitleRef
import com.github.korurg.feature.collection.ui.mapper.toTitleRef
import com.github.korurg.feature.collection.ui.mapper.viewModeOf
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.ui.i18n.localizedText
import org.koin.compose.koinInject
import androidx.compose.foundation.lazy.grid.items as gridItems

/** Entry point of the collection screen. */
@Composable
internal fun CollectionPage(
    onOpenTitle: (CollectionTitleRef) -> Unit,
    stateHolder: CollectionStateHolder = koinInject(),
) {
    val state by stateHolder.state.collectAsState()
    DisposableEffect(stateHolder) {
        stateHolder.onScreenEntered()
        onDispose { stateHolder.onScreenExited() }
    }
    val actions = remember(stateHolder, onOpenTitle) {
        CollectionActions(
            onSectionSelected = stateHolder::onSectionSelected,
            onQueryChanged = stateHolder::onQueryChanged,
            onSortChanged = stateHolder::onSortChanged,
            onViewModeToggle = stateHolder::onViewModeToggle,
            onRetry = { stateHolder.onIntent(CollectionIntent.Retry) },
            onLoadMore = stateHolder::onLoadMore,
            onOpenTitle = { item -> onOpenTitle(item.toTitleRef()) },
            onContinue = { item -> stateHolder.onIntent(CollectionIntent.Continue(item)) },
            onWatchFromStart = { item -> stateHolder.onIntent(CollectionIntent.WatchFromStart(item)) },
            onRemoveHistory = { item -> stateHolder.onIntent(CollectionIntent.RemoveRequested(item)) },
            onNoticeDismissed = { stateHolder.onIntent(CollectionIntent.NoticeDismissed) },
            onRemoveDismissed = { stateHolder.onIntent(CollectionIntent.RemoveDismissed) },
            onRemoveConfirmed = { stateHolder.onIntent(CollectionIntent.RemoveConfirmed) },
        )
    }
    CollectionContent(state = state, actions = actions)
}

@Composable
private fun CollectionContent(state: CollectionUiState, actions: CollectionActions) {
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CollectionHeader(state, actions)
        CollectionStatusTabs(
            selected = state.section,
            counts = state.counts,
            onSelect = actions.onSectionSelected,
        )
        CollectionSearchRow(state, actions)
        CollectionBody(state, actions)
    }
    state.pendingRemoval?.let { item ->
        CollectionRemoveDialog(
            item = item,
            onConfirm = actions.onRemoveConfirmed,
            onDismiss = actions.onRemoveDismissed,
        )
    }
    state.notice?.let { notice ->
        CollectionNoticeDialog(notice = notice, onDismiss = actions.onNoticeDismissed)
    }
}

@Composable
private fun CollectionNoticeDialog(notice: MessageKey, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(localizedText("collection")) },
        text = { Text(localizedText(notice)) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(localizedText("close")) }
        },
    )
}

@Composable
private fun CollectionHeader(state: CollectionUiState, actions: CollectionActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(localizedText("collection"), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.weight(1f))
        CollectionViewToggle(
            mode = state.viewModeOf(state.section),
            onToggle = actions.onViewModeToggle,
        )
    }
}

@Composable
private fun CollectionSearchRow(state: CollectionUiState, actions: CollectionActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = state.query,
            onValueChange = actions.onQueryChanged,
            singleLine = true,
            placeholder = { Text(localizedText("collectionSearchPlaceholder")) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { actions.onQueryChanged("") }) {
                        Icon(Icons.Default.Close, contentDescription = localizedText("clear"))
                    }
                }
            },
            modifier = Modifier.weight(1f),
        )
        FilterChip(
            selected = state.sort == CollectionSort.NEWEST,
            onClick = { actions.onSortChanged(CollectionSort.NEWEST) },
            label = { Text(localizedText("collectionSortNewest")) },
        )
        FilterChip(
            selected = state.sort == CollectionSort.OLDEST,
            onClick = { actions.onSortChanged(CollectionSort.OLDEST) },
            label = { Text(localizedText("collectionSortOldest")) },
        )
    }
}

@Composable
private fun ColumnScope.CollectionBody(state: CollectionUiState, actions: CollectionActions) {
    when {
        state.loading && state.items.isEmpty() -> {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                CollectionLoadingSkeleton(viewMode = state.viewModeOf(state.section))
            }
        }

        state.items.isEmpty() -> {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                CollectionEmptyState(state = state, onRetry = actions.onRetry)
            }
        }

        else -> {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (state.viewModeOf(state.section)) {
                    CollectionViewMode.LIST -> CollectionList(state, actions)
                    CollectionViewMode.GRID -> CollectionGrid(state, actions)
                }
            }
            if (state.hasMore && !state.loadingMore) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Button(onClick = actions.onLoadMore) {
                        Text(localizedText("collectionLoadMore"))
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionList(state: CollectionUiState, actions: CollectionActions) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 8.dp),
    ) {
        items(state.items, key = { it.titleId }) { item ->
            CollectionItemRow(
                item = item,
                canPlay = state.playbackAvailable,
                actions = itemActions(item, actions),
            )
        }
        if (state.loadingMore) {
            items(COLLECTION_LOAD_MORE_SKELETON_COUNT) { CollectionItemRowSkeleton() }
        }
    }
}

@Composable
private fun CollectionGrid(state: CollectionUiState, actions: CollectionActions) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 140.dp),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 8.dp),
    ) {
        gridItems(state.items, key = { it.titleId }) { item ->
            CollectionPosterCard(
                item = item,
                canPlay = state.playbackAvailable,
                actions = itemActions(item, actions),
            )
        }
        if (state.loadingMore) {
            items(COLLECTION_LOAD_MORE_SKELETON_COUNT) { CollectionPosterSkeleton() }
        }
    }
}

private fun itemActions(item: CollectionItemUiState, actions: CollectionActions) = CollectionItemActions(
    onOpen = { actions.onOpenTitle(item) },
    onContinue = { actions.onContinue(item) },
    onWatchFromStart = { actions.onWatchFromStart(item) },
    onRemoveHistory = { actions.onRemoveHistory(item) },
)
