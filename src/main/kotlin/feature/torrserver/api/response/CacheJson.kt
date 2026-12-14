package com.github.korurg.feature.torrserver.api.response

import kotlinx.serialization.json.Json

/** Parser for [TorrentDataCache]; the server's extra keys are not a failure. */
internal val cacheJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}
