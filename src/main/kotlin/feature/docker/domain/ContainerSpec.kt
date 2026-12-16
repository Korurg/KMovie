package com.github.korurg.feature.docker.domain

/** Arguments of `docker run` for one container. */
data class ContainerSpec(
    val name: String,
    val image: String,
    val labels: Map<String, String> = emptyMap(),
    val environment: Map<String, String> = emptyMap(),
    val ports: List<PortBinding> = emptyList(),
    val mounts: List<MountPoint> = emptyList(),
    val restartPolicy: String? = null,
    val removeOnExit: Boolean = false,
    /** Container filesystem mounts that live in RAM (`--tmpfs`), e.g. a browser `/tmp`. */
    val tmpfs: List<String> = emptyList(),
    /** User-defined Docker network (`--network`); `null` keeps the default bridge. */
    val network: String? = null,
    /** Extra host entries (`--add-host host:ip`), e.g. `host.docker.internal:host-gateway`. */
    val extraHosts: List<String> = emptyList(),
)
