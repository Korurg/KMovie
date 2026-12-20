package com.github.korurg.feature.docker.client

import com.github.korurg.feature.docker.domain.ContainerSpec

/** `docker run` arguments for [spec], one argument per element: nothing goes through a shell. */
internal fun runArguments(dockerBinary: String, spec: ContainerSpec): List<String> = buildList {
    add(dockerBinary)
    add("run")
    add("-d")
    add("--name")
    add(spec.name)
    for ((key, value) in spec.labels) {
        add("--label")
        add("$key=$value")
    }
    for ((key, value) in spec.environment) {
        add("-e")
        add("$key=$value")
    }
    for (port in spec.ports) {
        add("-p")
        add("${port.hostIp}:${port.hostPort}:${port.containerPort}")
    }
    for (mount in spec.mounts) {
        add("-v")
        add("${mount.source}:${mount.destination}")
    }
    spec.restartPolicy?.let { policy ->
        add("--restart")
        add(policy)
    }
    if (spec.removeOnExit) add("--rm")
    for (mount in spec.tmpfs) {
        add("--tmpfs")
        add(mount)
    }
    spec.network?.let { network ->
        add("--network")
        add(network)
    }
    for (host in spec.extraHosts) {
        add("--add-host")
        add(host)
    }
    add(spec.image)
}
