package com.github.korurg.configuration.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class FlareSolverrMode {
    /** Docker. */
    @SerialName("docker")
    DOCKER,

    /** Remote. */
    @SerialName("remote")
    REMOTE,
}
