package com.github.korurg.feature.jackett.domain

import com.github.korurg.feature.docker.domain.ContainerSnapshot

/**
 * Container names, labels and network of one Jackett/FlareSolverr pair.
 *
 * Names are derived from the connection id, never from its list position, so moving a
 * connection up or down only changes priority and never recreates its container.
 */
object JackettContainers {
    /** Managed label. */
    const val MANAGED_LABEL = "kmovie.managed"

    /** Jackett label value. */
    const val JACKETT_LABEL_VALUE = "jackett"

    /** Flaresolverr label value. */
    const val FLARESOLVERR_LABEL_VALUE = "flaresolverr-jackett"

    /** Connection label. */
    const val CONNECTION_LABEL = "kmovie.connection"

    /** Tmpfs MB label. */
    const val TMPFS_MB_LABEL = "kmovie.tmpfs.mb"

    /** Host network label. */
    const val HOST_NETWORK_LABEL = "kmovie.host-network"

    fun jackettName(connectionId: String): String = "kmovie-jackett-$connectionId"

    fun flareSolverrName(connectionId: String): String = "kmovie-flaresolverr-$connectionId"

    fun networkName(connectionId: String): String = "kmovie-jackett-net-$connectionId"

    fun ownsJackett(snapshot: ContainerSnapshot, connectionId: String): Boolean =
        snapshot.labels[MANAGED_LABEL] == JACKETT_LABEL_VALUE && snapshot.labels[CONNECTION_LABEL] == connectionId

    fun ownsFlareSolverr(snapshot: ContainerSnapshot, connectionId: String): Boolean =
        snapshot.labels[MANAGED_LABEL] == FLARESOLVERR_LABEL_VALUE && snapshot.labels[CONNECTION_LABEL] == connectionId
}
