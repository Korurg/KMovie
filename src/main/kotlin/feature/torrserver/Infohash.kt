package com.github.korurg.feature.torrserver

import io.github.oshai.kotlinlogging.KotlinLogging
import java.net.URI

private val logger = KotlinLogging.logger {}

/**
 * Extracts an infohash from what the app is about to hand to TorrServer.
 *
 * TorrServer has no torrent id, so the infohash is the only key that can tie a
 * database row to a server torrent. It is derived locally, which lets the database
 * record be written before the server answers.
 *
 * Supported inputs:
 * - `magnet:?xt=urn:btih:<40 hex>` — the hash is used as is;
 * - `magnet:?xt=urn:btih:<32 base32>` — decoded to 20 bytes, then hex;
 * - a bare 40-character hex or 32-character base32 hash;
 * - anything else (`.torrent` URL, `torrs://` token) — `null`, the caller falls
 *   back to the hash TorrServer reports in the `add` response.
 */
fun extractInfohash(link: String): String? {
    val trimmed = link.trim()
    if (trimmed.startsWith("magnet:", ignoreCase = true)) {
        return magnetInfohash(trimmed)
    }
    return hashFromToken(trimmed)
}

private fun magnetInfohash(magnet: String): String? {
    val query = runCatching { URI(magnet).rawQuery }
        .onFailure {
            // The throwable may carry the original link, which can hold a private
            // tracker passkey, so only the fallback is logged.
            logger.debug { "torrserver: cannot parse magnet URI, falling back to manual parsing" }
        }
        .getOrNull()
        ?: magnet.substringAfter('?', "").substringBefore('#')
    if (query.isEmpty()) return null
    return query.split('&')
        .asSequence()
        .mapNotNull { part ->
            val name = part.substringBefore('=').lowercase()
            if (name != "xt") return@mapNotNull null
            part.substringAfter('=', "").trim()
        }
        .mapNotNull { xt ->
            val value = xt.substringAfter("urn:btih:", "").ifEmpty { return@mapNotNull null }
            hashFromToken(value)
        }
        .firstOrNull()
}

/** Accepts a 40-character hex or a 32-character base32 infohash. */
private fun hashFromToken(token: String): String? {
    val value = token.trim()
    return when {
        value.length == HEX_LENGTH && value.all { it.isHexDigit() } -> value.lowercase()

        value.length == BASE32_LENGTH -> runCatching {
            val bytes = base32Decode(value)
            if (bytes.size != HASH_BYTES) return null
            bytes.joinToString("") { "%02x".format(it) }
        }.onFailure {
            logger.debug { "torrserver: invalid base32 infohash" }
        }.getOrNull()

        else -> null
    }
}

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

/** RFC 4648 base32 without padding, as used by BitTorrent `btih`. */
private fun base32Decode(input: String): ByteArray {
    val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    val output = ArrayList<Byte>(HASH_BYTES)
    var buffer = 0
    var bits = 0
    input.uppercase().forEach { char ->
        val value = alphabet.indexOf(char)
        require(value >= 0) { "not a base32 character: $char" }
        buffer = (buffer shl BASE32_BITS) or value
        bits += BASE32_BITS
        if (bits >= BYTE_BITS) {
            bits -= BYTE_BITS
            output.add(((buffer shr bits) and BYTE_MASK).toByte())
        }
    }
    return output.toByteArray()
}

private const val HEX_LENGTH = 40
private const val BASE32_LENGTH = 32
private const val HASH_BYTES = 20
private const val BASE32_BITS = 5
private const val BYTE_BITS = 8
private const val BYTE_MASK = 0xFF
