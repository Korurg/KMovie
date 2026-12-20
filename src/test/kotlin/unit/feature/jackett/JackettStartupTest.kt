package com.github.korurg.unit.feature.jackett

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.JackettConfig
import com.github.korurg.configuration.model.RemoteJackettInstance
import com.github.korurg.feature.jackett.JackettDockerService
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Only a first-priority Docker connection starts with the app. */
class JackettStartupTest {

    private val docker = DockerJackettConnection(id = "d1")
    private val remote = RemoteJackettInstance(id = "r1", url = "https://j.example", apiKey = "k")

    @Test
    fun `first priority docker connection is selected`() {
        val selected = JackettDockerService.startupDockerConnection(JackettConfig(connections = listOf(docker, remote)))

        assertEquals("d1", selected?.id)
    }

    @Test
    fun `a remote first priority does not start docker at startup`() {
        assertNull(JackettDockerService.startupDockerConnection(JackettConfig(connections = listOf(remote, docker))))
    }

    @Test
    fun `a fresh default config selects its docker connection`() {
        assertEquals("default", JackettDockerService.startupDockerConnection(JackettConfig.default())?.id)
    }
}
