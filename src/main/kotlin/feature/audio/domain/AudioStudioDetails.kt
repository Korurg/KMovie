package com.github.korurg.feature.audio.domain

/** A dubbing studio with its priority and aliases, as the settings page edits it. */
data class AudioStudioDetails(
    /** Identifier. */
    val id: Long,
    /** Canonical display name. */
    val name: String,
    /** Priority, 1 (last resort) to 5 (most wanted). */
    val rating: Int,
    /** Every known spelling, sorted by text. */
    val aliases: List<AudioAliasDetails>,
)
