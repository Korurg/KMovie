package com.github.korurg.shared.serialization

import kotlinx.serialization.json.Json

/**
 * The JSON configurations shared by the application layers.
 *
 * Each layer gets the settings its format needs, instead of one serializer tuned for the
 * user-facing config also shaping requests and cache payloads.
 */
object AppJson {
    /** User-facing JSON files such as `config.json` and Jackett's `ServerConfig.json`. */
    val file = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /** Requests and responses of external services: compact, defaults and nulls omitted. */
    val network = Json {
        encodeDefaults = false
        explicitNulls = false
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /** Local cache and state JSON stored by the app. */
    val cache = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }
}
