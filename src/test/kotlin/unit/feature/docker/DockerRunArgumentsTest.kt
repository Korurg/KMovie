package com.github.korurg.unit.feature.docker

import com.github.korurg.feature.docker.client.runArguments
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

    @Test
    fun `tmpfs mounts go to docker as --tmpfs`() {
        val spec = ContainerSpec(
            name = "x",
            image = "img",
            tmpfs = listOf("/tmp:size=256M,mode=1777"),
        )

        val args = runArguments("docker", spec)

        assertTrue(
            args.windowed(2).contains(listOf("--tmpfs", "/tmp:size=256M,mode=1777")),
            "expected a --tmpfs pair, got $args",
        )
    }

    @Test
    fun `a network flag carries the user-defined network`() {
        val spec = ContainerSpec(name = "x", image = "img", network = "kmovie-net")

        val args = runArguments("docker", spec)

        assertTrue(
            args.windowed(2).contains(listOf("--network", "kmovie-net")),
            "expected a --network pair, got $args",
        )
    }

    @Test
    fun `extra hosts are passed as --add-host`() {
        val spec = ContainerSpec(
            name = "x",
            image = "img",
            extraHosts = listOf("host.docker.internal:host-gateway"),
        )

        val args = runArguments("docker", spec)

        assertTrue(
            args.windowed(2).contains(listOf("--add-host", "host.docker.internal:host-gateway")),
            "expected an --add-host pair, got $args",
        )
    }
}
