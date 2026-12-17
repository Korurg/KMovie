package com.github.korurg.feature.torrserver.domain

import com.github.korurg.feature.docker.domain.ContainerSnapshot

/**
 * The container kmovie creates for TorrServer and the label it marks it with.
 *
 * kmovie only manages a container carrying [MANAGED_LABEL], so a foreign container
 * that happens to share [NAME] is never stopped or removed.
 */
object TorrServerContainer {
    const val NAME = "kmovie-torrserver"
    const val MANAGED_LABEL = "kmovie.managed"

    /** Managed label value. */
    const val MANAGED_LABEL_VALUE = "torrserver"

    /** Whether [snapshot] is the container this app created. */
    fun owns(snapshot: ContainerSnapshot): Boolean = snapshot.labels[MANAGED_LABEL] == MANAGED_LABEL_VALUE
}
