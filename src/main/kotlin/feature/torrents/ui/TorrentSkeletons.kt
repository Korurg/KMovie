package com.github.korurg.feature.torrents.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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

private const val STAT_TILE_SKELETON_COUNT = 4
private const val TORRENT_SKELETON_COUNT = 4
private const val ACTION_SKELETON_COUNT = 3

/** Loading placeholder of the four stat tiles and the cache budget caption. */
@Composable
internal fun TorrentStatsSkeleton() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.height(IntrinsicSize.Max),
    ) {
        repeat(STAT_TILE_SKELETON_COUNT) {
            StatTileSkeleton(Modifier.weight(1f).fillMaxHeight())
        }
    }
    SkeletonBox(Modifier.width(260.dp).height(12.dp), RoundedCornerShape(4.dp))
}

@Composable
private fun StatTileSkeleton(modifier: Modifier = Modifier) {
    Surface(color = CardColor, shape = RoundedCornerShape(10.dp), modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            SkeletonBox(Modifier.width(72.dp).height(12.dp), RoundedCornerShape(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SkeletonBox(Modifier.width(64.dp).height(18.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.width(92.dp).height(10.dp), RoundedCornerShape(4.dp))
            }
        }
    }
}

/** Loading placeholders of the torrent cards; fills the remaining screen height. */
@Composable
internal fun ColumnScope.TorrentSkeletonList() {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().weight(1f),
    ) {
        items(TORRENT_SKELETON_COUNT) { TorrentCardSkeleton() }
    }
}

@Composable
private fun TorrentCardSkeleton() {
    Surface(
        color = CardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                SkeletonBox(Modifier.size(width = 32.dp, height = 42.dp), RoundedCornerShape(5.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SkeletonBox(Modifier.fillMaxWidth().height(14.dp), RoundedCornerShape(4.dp))
                    SkeletonBox(Modifier.width(180.dp).height(10.dp), RoundedCornerShape(4.dp))
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SkeletonBox(Modifier.width(72.dp).height(18.dp), RoundedCornerShape(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        SkeletonBox(Modifier.width(48.dp).height(10.dp), RoundedCornerShape(4.dp))
                        SkeletonBox(Modifier.width(48.dp).height(10.dp), RoundedCornerShape(4.dp))
                    }
                }
            }
            SkeletonBox(Modifier.fillMaxWidth().height(5.dp), RoundedCornerShape(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SkeletonBox(Modifier.width(100.dp).height(10.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.width(60.dp).height(10.dp), RoundedCornerShape(4.dp))
                Spacer(Modifier.weight(1f))
                repeat(ACTION_SKELETON_COUNT) {
                    SkeletonBox(Modifier.size(26.dp), CircleShape)
                }
            }
        }
    }
}
