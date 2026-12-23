package com.github.korurg.feature.audio.ui

/** One name of a studio as the settings list shows it. */
data class AudioStudioAliasItem(
    /** Spelling shown in the chip. */
    val alias: String,
    /** Normalized key used to remove the alias. */
    val normalizedKey: String,
    /** Whether the alias may be removed; the canonical spelling is protected. */
    val removable: Boolean,
)
