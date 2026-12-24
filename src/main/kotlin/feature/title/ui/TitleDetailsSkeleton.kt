package com.github.korurg.feature.title.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.theme.CardColor
import com.github.korurg.ui.widgets.SkeletonBox

internal const val RELEASE_SKELETON_COUNT = 4
private const val GENRE_SKELETON_COUNT = 3
private const val SEASON_SKELETON_COUNT = 3
private const val EPISODE_SKELETON_ROWS = 3
private const val FILTER_ROW_SKELETON_COUNT = 3
private const val FILTER_CHIP_SKELETON_COUNT = 3

/** Loading placeholder of the whole title card; the back button stays usable while loading. */
@Composable
internal fun TitleDetailsSkeleton(isSeries: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = localizedText("back"))
            }
            SkeletonBox(Modifier.width(240.dp).height(20.dp), RoundedCornerShape(4.dp))
            Spacer(Modifier.weight(1f))
            SkeletonBox(Modifier.width(96.dp).height(32.dp), RoundedCornerShape(8.dp))
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(CardBlockSpacing),
        ) {
            item(key = "skeleton-hero") { TitleHeroSkeleton() }
            if (isSeries) {
                item(key = "skeleton-episodes") { TitleEpisodesSkeleton() }
            }
            item(key = "skeleton-release-header") { ReleaseHeaderSkeleton() }
            items(RELEASE_SKELETON_COUNT) { ReleaseRowSkeleton() }
        }
    }
}

@Composable
private fun TitleHeroSkeleton() {
    CardSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SkeletonBox(
                Modifier.size(CardPosterWidth, CardPosterHeight),
                RoundedCornerShape(6.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonBox(Modifier.width(280.dp).height(28.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.width(190.dp).height(14.dp), RoundedCornerShape(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(Modifier.width(70.dp).height(20.dp), RoundedCornerShape(4.dp))
                    SkeletonBox(Modifier.width(56.dp).height(14.dp), RoundedCornerShape(4.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(GENRE_SKELETON_COUNT) {
                        SkeletonBox(Modifier.width(72.dp).height(18.dp), RoundedCornerShape(9.dp))
                    }
                }
                SkeletonBox(Modifier.fillMaxWidth().height(12.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.fillMaxWidth().height(12.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.width(220.dp).height(12.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.width(150.dp).height(40.dp), RoundedCornerShape(8.dp))
            }
        }
    }
}

@Composable
private fun TitleEpisodesSkeleton() {
    CardSurface {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SkeletonBox(Modifier.width(160.dp).height(20.dp), RoundedCornerShape(4.dp))
            SkeletonBox(Modifier.width(90.dp).height(12.dp), RoundedCornerShape(4.dp))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 10.dp),
        ) {
            repeat(SEASON_SKELETON_COUNT) {
                SkeletonBox(Modifier.width(76.dp).height(30.dp), RoundedCornerShape(8.dp))
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 12.dp),
        ) {
            SkeletonBox(Modifier.width(140.dp).height(16.dp), RoundedCornerShape(4.dp))
            SkeletonBox(Modifier.width(70.dp).height(12.dp), RoundedCornerShape(4.dp))
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 10.dp),
        ) {
            repeat(EPISODE_SKELETON_ROWS) { EpisodeRowSkeleton() }
        }
    }
}

@Composable
private fun EpisodeRowSkeleton() {
    Surface(
        color = CardColor,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonBox(Modifier.width(18.dp).height(14.dp), RoundedCornerShape(4.dp))
            SkeletonBox(Modifier.size(58.dp, 34.dp), RoundedCornerShape(6.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SkeletonBox(Modifier.width(220.dp).height(14.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.width(150.dp).height(10.dp), RoundedCornerShape(4.dp))
            }
            SkeletonBox(Modifier.size(30.dp), CircleShape)
        }
    }
}

@Composable
private fun ReleaseHeaderSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SkeletonBox(Modifier.width(150.dp).height(20.dp), RoundedCornerShape(4.dp))
            SkeletonBox(Modifier.width(52.dp).height(12.dp), RoundedCornerShape(4.dp))
        }
        repeat(FILTER_ROW_SKELETON_COUNT) { FilterRowSkeleton() }
        SkeletonBox(Modifier.width(220.dp).height(10.dp), RoundedCornerShape(4.dp))
    }
}

@Composable
private fun FilterRowSkeleton() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SkeletonBox(Modifier.width(64.dp).height(12.dp), RoundedCornerShape(4.dp))
        repeat(FILTER_CHIP_SKELETON_COUNT) {
            SkeletonBox(Modifier.width(76.dp).height(28.dp), RoundedCornerShape(8.dp))
        }
    }
}

@Composable
internal fun ReleaseRowSkeleton() {
    Surface(
        color = CardColor,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SkeletonBox(Modifier.fillMaxWidth().height(16.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.width(170.dp).height(11.dp), RoundedCornerShape(4.dp))
                SkeletonBox(Modifier.width(120.dp).height(10.dp), RoundedCornerShape(4.dp))
            }
            SkeletonBox(Modifier.width(96.dp).height(40.dp), RoundedCornerShape(20.dp))
        }
    }
}
