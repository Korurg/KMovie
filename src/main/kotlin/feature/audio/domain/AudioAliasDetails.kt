package com.github.korurg.feature.audio.domain

/** One spelling of a studio's name. */
data class AudioAliasDetails(
    /** Spelling shown to the user. */
    val alias: String,
    /** Normalized key used to remove the alias. */
    val normalizedKey: String,
    /** Whether the alias may be removed; the canonical spelling is protected. */
    val removable: Boolean,
)
