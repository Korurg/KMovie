package com.github.korurg.feature.title.domain

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private const val INFOHASH_LENGTH = 40

/**
 * A magnet link for an infohash, built by the title card for its torrent block.
 *
 * An infohash is 40 hex characters; anything else is not a torrent and answers `null`,
 * which is how the copy action hides itself.
 */
fun titleMagnetLink(hash: String, name: String? = null): String? {
    val normalized = hash.trim().lowercase()
    if (normalized.length != INFOHASH_LENGTH || !normalized.all { it in '0'..'9' || it in 'a'..'f' }) {
        return null
    }
    val title = name?.trim()?.takeIf { it.isNotEmpty() }
        ?.let { "&dn=" + URLEncoder.encode(it, StandardCharsets.UTF_8) }
        .orEmpty()
    return "magnet:?xt=urn:btih:$normalized$title"
}
