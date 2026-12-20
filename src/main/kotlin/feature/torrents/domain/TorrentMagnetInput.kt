package com.github.korurg.feature.torrents.domain

private val INFOHASH = Regex("^[0-9a-fA-F]{40}$")

/** Whether [link] is a magnet, an http(s) `.torrent` URL or a bare infohash. */
fun isValidTorrentLink(link: String): Boolean {
    val value = link.trim()
    return value.startsWith("magnet:") ||
        value.startsWith("http://") ||
        value.startsWith("https://") ||
        value.matches(INFOHASH)
}
