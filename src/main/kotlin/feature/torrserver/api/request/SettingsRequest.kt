package com.github.korurg.feature.torrserver.api.request

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Request body of `POST /settings`. */
@Serializable
internal data class SettingsRequest(
    val action: String,
    val sets: JsonObject? = null,
)
