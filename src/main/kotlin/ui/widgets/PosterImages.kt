package com.github.korurg.ui.widgets

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import io.github.oshai.kotlinlogging.KotlinLogging
import java.nio.file.Path
import javax.imageio.ImageIO

private val logger = KotlinLogging.logger {}

/**
 * Decoded poster images for Compose.
 *
 * `TmdbPosterService` keeps the bytes on disk; decoding them again on every
 * recomposition would cost a PNG decode per frame while a grid scrolls. A small LRU
 * map of [ImageBitmap] bounds that: posters a screen shows at once fit, and the ones
 * scrolled out do not need to be kept.
 *
 * The key is the poster path and requested size, so a screen opened after another
 * one can paint an already decoded poster on its first frame without waiting for
 * the cache file check. The cache file's modification time changes on every hit
 * (it is the LRU timestamp), so it cannot be part of the key.
 */
object PosterImages {
    private const val MAX_DECODED = 120

    private data class Key(val posterPath: String, val size: String)

    private val decoded = object : LinkedHashMap<Key, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, ImageBitmap>?) = size > MAX_DECODED
    }

    /** Already decoded poster, or `null` when it has not been loaded yet. */
    fun cached(posterPath: String, size: String): ImageBitmap? = synchronized(decoded) {
        decoded[Key(posterPath, size)]
    }

    /** Decodes [file] and remembers it; `null` when it cannot be read. */
    fun load(posterPath: String, size: String, file: Path): ImageBitmap? = synchronized(decoded) {
        val key = Key(posterPath, size)
        decoded[key]?.let { return it }
        val loaded = runCatching { ImageIO.read(file.toFile()) }
        loaded.exceptionOrNull()?.let { logger.warn(it) { "ui: cannot read poster $file" } }
        val image = loaded.getOrNull()
        if (image == null && loaded.isSuccess) logger.warn { "ui: cannot decode poster $file" }
        image?.toComposeImageBitmap()?.also { decoded[key] = it }
    }
}
