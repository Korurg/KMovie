package com.github.korurg.feature.collection.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.widgets.SkeletonBox

internal const val COLLECTION_LOAD_MORE_SKELETON_COUNT = 2
private const val SKELETON_LIST_ROWS = 6
private const val SKELETON_GRID_CARDS = 8

/** Loading placeholder for the collection body in the selected view mode. */
@Composable
internal fun CollectionLoadingSkeleton(viewMode: CollectionViewMode, modifier: Modifier = Modifier) {
    when (viewMode) {
        CollectionViewMode.LIST -> LazyColumn(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            items(SKELETON_LIST_ROWS) { CollectionItemRowSkeleton() }
        }

        CollectionViewMode.GRID -> LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 140.dp),
            modifier = modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            items(SKELETON_GRID_CARDS) { CollectionPosterSkeleton() }
        }
    }
}

@Composable
internal fun CollectionItemRowSkeleton() {
    Surface(
        color = CardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonBox(Modifier.width(64.dp).height(96.dp), RoundedCornerShape(6.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SkeletonBox(Modifier.fillMaxWidth().height(18.dp), RoundedCornerShape(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SkeletonBox(Modifier.width(48.dp).height(16.dp), RoundedCornerShape(4.dp))
                    SkeletonBox(Modifier.width(140.dp).height(12.dp), RoundedCornerShape(4.dp))
                }
                SkeletonBox(Modifier.fillMaxWidth().height(12.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.fillMaxWidth().height(4.dp), RoundedCornerShape(2.dp))
                SkeletonBox(Modifier.width(72.dp).height(10.dp), RoundedCornerShape(4.dp))
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SkeletonBox(Modifier.width(24.dp).height(24.dp), CircleShape)
                SkeletonBox(Modifier.width(120.dp).height(36.dp), RoundedCornerShape(18.dp))
            }
        }
    }
}

@Composable
internal fun CollectionPosterSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(COLLECTION_POSTER_ASPECT_RATIO)) {
            SkeletonBox(Modifier.fillMaxSize(), RoundedCornerShape(6.dp))
        }
        SkeletonBox(Modifier.fillMaxWidth().height(14.dp), RoundedCornerShape(4.dp))
        SkeletonBox(Modifier.width(96.dp).height(14.dp), RoundedCornerShape(4.dp))
        SkeletonBox(Modifier.width(32.dp).height(10.dp), RoundedCornerShape(4.dp))
    }
}
