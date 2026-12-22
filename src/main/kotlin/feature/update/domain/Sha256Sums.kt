package com.github.korurg.feature.update.domain

/**
 * Parser for the `SHA256SUMS` file published with a release.
 *
 * It accepts the standard `sha256sum` text (`<hash>  <name>`) and binary
 * (`<hash> *<name>`) lines. A malformed line or a repeated file name makes the whole
 * listing invalid, because either could pick the wrong checksum silently.
 */
object Sha256Sums {
    private val LINE = Regex("""^([0-9a-fA-F]{64}) [ *](.+)$""")

    /** File name to lowercase SHA-256 map, or `null` when the listing is malformed or ambiguous. */
    fun parse(text: String): Map<String, String>? {
        val checksums = linkedMapOf<String, String>()
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val match = LINE.matchEntire(line) ?: return null
            val hash = match.groupValues[1].lowercase()
            val fileName = match.groupValues[2]
            if (checksums.put(fileName, hash) != null) return null
        }
        return checksums
    }
}
