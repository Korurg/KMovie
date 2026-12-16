package com.github.korurg.configuration.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class FlareSolverrMode {
    @SerialName("docker")
    DOCKER,

    @SerialName("remote")
    REMOTE,
}
