package com.github.korurg.ui.tmdb

import java.awt.image.BufferedImage
import java.io.File

/**
 * Decoded poster images for Compose.
 *
 * [com.github.korurg.tmdb.TmdbPosterCache] keeps the bytes on disk; decoding them
 * again on every recomposition would cost a PNG decode per frame while a grid
 * scrolls. A small LRU map of [BufferedImage] bounds that: posters a screen shows at
 * once fit, and the ones scrolled out do not need to be kept.
 */
object PosterImages {
    private const val MAX_DECODED = 120

    private val decoded = object : LinkedHashMap<String, BufferedImage>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BufferedImage>?) =
            size > MAX_DECODED
    }

    /** Decoded image for a cached poster file; `null` when it cannot be read. */
    fun load(path: String): BufferedImage? = synchronized(decoded) {
        decoded[path] ?: runCatching { javax.imageio.ImageIO.read(File(path)) }
            .getOrNull()
            ?.also { decoded[path] = it }
    }
}
