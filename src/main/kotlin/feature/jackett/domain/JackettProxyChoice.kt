package com.github.korurg.feature.jackett.domain

/** One usable proxy offered to a Docker Jackett connection in the settings screen. */
data class JackettProxyChoice(
    /** Identifier. */
    val id: String,
    /** Display name. */
    val displayName: String,
    /** Host. */
    val host: String,
)
