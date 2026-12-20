package com.github.korurg.feature.jackett.docker

import com.github.korurg.configuration.ConfigurationService
import com.github.korurg.feature.docker.DockerNetworkService
import com.github.korurg.feature.docker.DockerService
import com.github.korurg.feature.jackett.client.JackettDockerClients
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

/** Collaborators shared by the Jackett Docker services. */
internal data class JackettDockerDependenciesService(
    val docker: DockerService,
    val network: DockerNetworkService,
    val configuration: ConfigurationService,
    val clients: JackettDockerClients,
    val scope: CoroutineScope,
    val ioDispatcher: CoroutineDispatcher,
    val states: JackettDockerStatesService,
)
