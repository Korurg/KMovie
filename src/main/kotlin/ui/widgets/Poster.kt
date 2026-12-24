package com.github.korurg.ui.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.github.korurg.ui.theme.PosterPlaceholderEnd
import com.github.korurg.ui.theme.PosterPlaceholderStart

private const val FALLBACK_INITIAL_LENGTH = 4

/**
 * A TMDB poster, served from the on-disk cache.
 *
 * The cache download is a coroutine, but the compose of a list happens per frame, so
 * the image is loaded once per path through [LaunchedEffect] and the previous frame's
 * image stays visible until the new one is ready. A missing poster keeps the mockup's
 * gradient placeholder rather than leaving a hole in the grid.
 */
@Composable
fun Poster(posterPath: String?, fallbackText: String?, modifier: Modifier = Modifier, size: String = "w342") {
    val store = LocalPosterImageStore.current
    val loader = remember(store) { store?.let(::PosterImageLoader) }
    val initialImage = remember(posterPath, size, loader) {
        posterPath?.takeIf { it.isNotBlank() }?.let { PosterImages.cached(it, size) }
    }
    var image by remember(posterPath, size, loader) { mutableStateOf(initialImage) }
    var failed by remember(posterPath, size, loader) { mutableStateOf(false) }

    LaunchedEffect(posterPath, size, loader) {
        if (posterPath.isNullOrBlank() || loader == null) return@LaunchedEffect
        val loaded = loader.load(posterPath, size)
        if (loaded == null) {
            if (image == null) failed = true
            return@LaunchedEffect
        }
        image = loaded
        failed = false
    }

    val loadingImage = !posterPath.isNullOrBlank() && loader != null && image == null && !failed

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.linearGradient(listOf(PosterPlaceholderStart, PosterPlaceholderEnd)),
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val bitmap = image
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = fallbackText,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (loadingImage) {
            SkeletonBox(Modifier.fillMaxSize())
        } else {
            Text(
                text = fallbackText?.take(FALLBACK_INITIAL_LENGTH).orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = if (failed) 0.7f else 0.4f),
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}
