package com.github.korurg.docker.domain

/**
 * The container kmovie creates for TorrServer and the label it marks it with.
 *
 * kmovie only manages a container carrying [MANAGED_LABEL], so a foreign container
 * that happens to share [NAME] is never stopped or removed.
 */
object TorrServerContainer {
    const val NAME = "kmovie-torrserver"
    const val MANAGED_LABEL = "kmovie.managed"
    const val MANAGED_LABEL_VALUE = "torrserver"
}
