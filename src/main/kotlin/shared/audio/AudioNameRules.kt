package com.github.korurg.shared.audio

/**
 * The match key of a dubbing name: lowercased, punctuation dropped, whitespace
 * collapsed. `LostFilm HD!` and `LostFilmHD` do not collapse to the same key —
 * the containment match in [namesMatch] is what joins them.
 */
fun normalizeAudioName(name: String): String = name.lowercase()
    .map { if (it.isLetterOrDigit() || it.isWhitespace()) it else ' ' }
    .joinToString("")
    .split(Regex("\\s+"))
    .filter { it.isNotEmpty() }
    .joinToString(" ")

/** Names a stream description or a probe title uses when it carries no studio at all. */
private val GENERIC_NAMES = setOf(
    "russian", "русский", "rus", "ru",
    "english", "английский", "en", "eng",
    "audio", "аудио", "original", "оригинал", "оригинальный",
    "multi", "ac3", "dts", "aac", "mp3", "stereo",
)

/** Whether a stream description or probe title carries no studio at all. */
fun isGenericAudioName(name: String?): Boolean {
    val key = name?.let(::normalizeAudioName).orEmpty()
    return key.isEmpty() || key in GENERIC_NAMES
}

/**
 * Whether [aliasKey] is a shorter part of [nameKey], so a new spelling of a
 * studio can be learned from it (`lostfilm` ⊂ `lostfilm mvo`).
 *
 * Only the longer name inherits the shorter one: `lost` never joins `lostfilm`.
 */
fun aliasFitsName(aliasKey: String, nameKey: String): Boolean {
    if (aliasKey.length < MIN_CONTAINMENT_LENGTH) return false
    return nameKey.contains(aliasKey)
}

/** Minimum length of the shorter name for the containment match in [namesMatch]. */
private const val MIN_CONTAINMENT_LENGTH = 4

/**
 * Whether two normalized keys spell the same studio.
 *
 * Equality joins exact aliases; containment joins the spellings that differ only
 * by a suffix or a quality tag (`lostfilm` ⊂ `lostfilm hd`, `lostfilm` ⊂
 * `lostfilmhd`). The length guard keeps two-letter tags (`hd`, `ac3`) from
 * swallowing a whole name.
 */
fun namesMatch(a: String, b: String): Boolean {
    if (a.isEmpty() || b.isEmpty()) return false
    if (a == b) return true
    val shorter = minOf(a, b)
    if (shorter.length < MIN_CONTAINMENT_LENGTH) return false
    return a.contains(b) || b.contains(a)
}
