package com.github.korurg.ui.widgets

import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Decoded poster images for Compose.
 *
 * [com.github.korurg.feature.tmdb.posters.TmdbPosterCache] keeps the bytes on disk; decoding
 * them again on every recomposition would cost a PNG decode per frame while a grid
 * scrolls. A small LRU map of [BufferedImage] bounds that: posters a screen shows at
 * once fit, and the ones scrolled out do not need to be kept.
 *
 * The key carries the file's modification time: a poster re-downloaded or cleared
 * under the same path must not keep showing the old decode.
 */
object PosterImages {
    private const val MAX_DECODED = 120

    private data class Key(val path: String, val modifiedAt: Long)

    private val decoded = object : LinkedHashMap<Key, BufferedImage>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, BufferedImage>?) = size > MAX_DECODED
    }

    /** Decoded image for a cached poster file; `null` when it cannot be read. */
    fun load(path: String): BufferedImage? = synchronized(decoded) {
        val file = File(path)
        val key = Key(path, file.lastModified())
        decoded[key] ?: runCatching { ImageIO.read(file) }
            .getOrNull()
            ?.also { decoded[key] = it }
    }
}
