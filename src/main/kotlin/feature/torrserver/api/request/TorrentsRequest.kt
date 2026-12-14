package com.github.korurg.feature.torrserver.api.request

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Request body of `POST /torrents` for `add`/`get`/`rem`/`drop`/`list`. */
@Serializable
internal data class TorrentsRequest(
    val action: String,
    val link: String? = null,
    val hash: String? = null,
    val title: String? = null,
    val category: String? = null,
    @SerialName("save_to_db") val saveToDb: Boolean? = null,
)
