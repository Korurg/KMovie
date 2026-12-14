package com.github.korurg.configuration.model

import kotlinx.serialization.Serializable

/**
 * External player settings.
 *
 * [executablePath] is what the user typed or what detection found; an empty value
 * means "not configured yet", and playback reports it instead of guessing.
 */
@Serializable
data class VlcConfig(
    val executablePath: String = "",
)
