package com.github.korurg.feature.docker.domain

/** Arguments of `docker run` for one container. */
data class ContainerSpec(
    /** Name. */
    val name: String,
    /** Image. */
    val image: String,
    /** Labels. */
    val labels: Map<String, String> = emptyMap(),
    /** Environment. */
    val environment: Map<String, String> = emptyMap(),
    /** Ports. */
    val ports: List<PortBinding> = emptyList(),
    /** Mounts. */
    val mounts: List<MountPoint> = emptyList(),
    /** Restart policy. */
    val restartPolicy: String? = null,
    /** Whether remove on exit. */
    val removeOnExit: Boolean = false,
    /** Container filesystem mounts that live in RAM (`--tmpfs`), e.g. a browser `/tmp`. */
    val tmpfs: List<String> = emptyList(),
    /** User-defined Docker network (`--network`); `null` keeps the default bridge. */
    val network: String? = null,
    /** Extra host entries (`--add-host host:ip`), e.g. `host.docker.internal:host-gateway`. */
    val extraHosts: List<String> = emptyList(),
)
