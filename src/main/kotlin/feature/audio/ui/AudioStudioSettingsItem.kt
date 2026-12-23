package com.github.korurg.feature.audio.ui

/** One studio row of the audio settings list. */
data class AudioStudioSettingsItem(
    /** Identifier. */
    val id: Long,
    /** Canonical display name. */
    val name: String,
    /** Priority, 1 (last resort) to 5 (most wanted). */
    val rating: Int,
    /** Every known spelling, sorted by text. */
    val aliases: List<AudioStudioAliasItem>,
)
