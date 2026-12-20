package com.github.korurg.ui.widgets

import androidx.compose.runtime.compositionLocalOf
import java.nio.file.Path

/** Resolves a poster path and size to a file in the on-disk poster cache. */
interface PosterImageStore {
    suspend fun cachedFile(posterPath: String, size: String): Path?
}

/** The poster store provided by the shell, so widgets do not know the TMDB feature. */
val LocalPosterImageStore = compositionLocalOf<PosterImageStore?> { null }
