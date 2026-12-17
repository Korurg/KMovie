package com.github.korurg.ui.widgets

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.github.korurg.feature.tmdb.posters.TmdbPosterCache
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads and decodes a cached poster image off the caller thread. */
internal class PosterImageLoader(
    private val cache: TmdbPosterCache,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun load(posterPath: String, size: String): ImageBitmap? {
        val file = cache.file(posterPath, size) ?: return null
        return withContext(ioDispatcher) {
            PosterImages.load(file.toString())?.toComposeImageBitmap()
        }
    }
}
