package com.github.korurg.configuration.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Minimum severity written to the application logs. */
@Serializable
enum class LogLevel {
    /** Everything, including diagnostic details. */
    @SerialName("debug")
    DEBUG,

    /** Normal lifecycle events and warnings. */
    @SerialName("info")
    INFO,

    /** Only warnings and errors. */
    @SerialName("warn")
    WARN,

    /** Only unexpected errors. */
    @SerialName("error")
    ERROR,
}
