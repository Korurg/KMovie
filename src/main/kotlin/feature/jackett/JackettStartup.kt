package com.github.korurg.feature.jackett

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.JackettConfig

/** The Docker connection that should warm up on application start: only the first priority one. */
fun startupDockerConnection(config: JackettConfig): DockerJackettConnection? =
    config.normalized().ordered.firstOrNull() as? DockerJackettConnection
