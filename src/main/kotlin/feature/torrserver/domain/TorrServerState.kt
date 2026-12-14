package com.github.korurg.feature.torrserver.domain

/** Lifecycle of the TorrServer container, shown in the side panel and settings. */
sealed interface TorrServerState {
    data object Idle : TorrServerState

    /** Pulling the image, creating the container or waiting for readiness. */
    data class Preparing(val messageKey: String, val detail: String? = null) : TorrServerState

    /** Server answers `/echo`. [managed] is false when kmovie attached to a foreign container. */
    data class Running(val version: String, val managed: Boolean) : TorrServerState

    /** The server will not start without an action from the user. */
    data class Failed(val messageKey: String, val detail: String? = null) : TorrServerState
}
