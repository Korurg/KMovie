package com.github.korurg.feature.collection.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.i18n.localizedText
import com.github.korurg.ui.widgets.Poster

internal const val COLLECTION_POSTER_ASPECT_RATIO = 2f / 3f

/** One collection item in the poster grid. */
@Composable
internal fun CollectionPosterCard(item: CollectionItemUiState, canPlay: Boolean, actions: CollectionItemActions) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = actions.onOpen),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(COLLECTION_POSTER_ASPECT_RATIO)) {
            Poster(
                posterPath = item.posterPath,
                fallbackText = item.name,
                modifier = Modifier.fillMaxSize(),
            )
            CollectionItemMenu(
                item = item,
                canPlay = canPlay,
                actions = actions,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item.releaseYear?.let { year ->
                Text(
                    text = year.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.weight(1f))
            if (item.favorite) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = localizedText("collectionFavorite"),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
