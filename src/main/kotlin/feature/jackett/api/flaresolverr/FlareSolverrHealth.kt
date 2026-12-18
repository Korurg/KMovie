package com.github.korurg.feature.jackett.api.flaresolverr

import kotlinx.serialization.Serializable

/** Response of FlareSolverr's `/health` endpoint. */
@Serializable
data class FlareSolverrHealth(
    /** Service state, `ok` when ready. */
    val status: String = "",
    /** Error or status message. */
    val message: String = "",
    /** FlareSolverr version. */
    val version: String = "",
)
