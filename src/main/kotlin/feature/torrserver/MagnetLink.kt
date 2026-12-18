package com.github.korurg.feature.torrserver

import io.github.oshai.kotlinlogging.KotlinLogging
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private val logger = KotlinLogging.logger {}

/**
 * A magnet link for an infohash, as the torrents screen copies it.
 *
 * TorrServer reports only the hash, so the link is built here: the hash of a torrent
 * in the library is the one piece of identity the server and the trackers agree on.
 * The name is percent-encoded because a torrent title routinely contains spaces,
 * dots and brackets.
 *
 * An infohash is 40 hex characters; anything else is not a torrent TorrServer can
 * hold and the caller gets `null`, which is how the copy action hides itself.
 */
fun magnetLink(hash: String, name: String? = null): String? {
    val normalized = hash.trim().lowercase()
    if (normalized.length != INFOHASH_LENGTH || !normalized.all { it in '0'..'9' || it in 'a'..'f' }) {
        logger.debug { "torrserver: cannot build a magnet link from an invalid infohash" }
        return null
    }
    val title = name?.trim()?.takeIf { it.isNotEmpty() }
        ?.let { "&dn=" + URLEncoder.encode(it, StandardCharsets.UTF_8) }
        .orEmpty()
    return "magnet:?xt=urn:btih:$normalized$title"
}

private const val INFOHASH_LENGTH = 40
