package com.github.korurg.feature.docker

import com.github.korurg.feature.docker.domain.ContainerSpec
import com.github.korurg.feature.docker.domain.MountPoint
import com.github.korurg.feature.docker.domain.PortBinding
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The `docker run` arguments are built from the spec, so the CLI stays free of any
 * one product: a container name, a port or an env variable is data here, not code.
 */
class DockerRunArgumentsTest {

    @Test
    fun `a plain container carries only its image`() {
        val args = runArguments("docker", ContainerSpec(name = "x", image = "img"))

        assertEquals(listOf("docker", "run", "-d", "--name", "x", "img"), args)
    }

    @Test
    fun `labels, env, ports and mounts keep their spec order`() {
        val spec = ContainerSpec(
            name = "kmovie-torrserver",
            image = "romash1982/torrserver:latest",
            labels = mapOf("kmovie.managed" to "torrserver"),
            environment = mapOf("TS_PORT" to "8090", "TS_CONF_PATH" to "/opt/ts/config"),
            ports = listOf(PortBinding(hostIp = "127.0.0.1", hostPort = 8090, containerPort = 8090)),
            mounts = listOf(MountPoint("/home/u/config", "/opt/ts/config")),
            restartPolicy = "no",
            removeOnExit = true,
        )

        val args = runArguments("docker", spec)

        assertEquals(
            listOf(
                "docker", "run", "-d",
                "--name", "kmovie-torrserver",
                "--label", "kmovie.managed=torrserver",
                "-e", "TS_PORT=8090",
                "-e", "TS_CONF_PATH=/opt/ts/config",
                "-p", "127.0.0.1:8090:8090",
                "-v", "/home/u/config:/opt/ts/config",
                "--restart", "no",
                "--rm",
                "romash1982/torrserver:latest",
            ),
            args,
        )
    }

    @Test
    fun `a path with a space stays one argument`() {
        val spec = ContainerSpec(
            name = "x",
            image = "img",
            mounts = listOf(MountPoint("/home/u/my movies", "/data")),
        )

        val args = runArguments("docker", spec)

        assertTrue("/home/u/my movies:/data" in args, "expected a single mount argument, got $args")
    }
}
