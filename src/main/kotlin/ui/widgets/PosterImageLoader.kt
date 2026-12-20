package com.github.korurg.ui.widgets

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads and decodes a cached poster image off the caller thread. */
internal class PosterImageLoader(
    private val store: PosterImageStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun load(posterPath: String, size: String): ImageBitmap? {
        val file = store.cachedFile(posterPath, size) ?: return null
        return withContext(ioDispatcher) {
            PosterImages.load(file.toString())?.toComposeImageBitmap()
        }
    }
}
