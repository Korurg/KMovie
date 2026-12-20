package com.github.korurg.feature.torrents.domain

/** TorrServer lifecycle as the torrents feature displays it. */
sealed interface TorrentsServerState {
    /** Not started yet. */
    data object Idle : TorrentsServerState

    /** Pulling the image, creating the container or waiting for readiness. */
    data class Preparing(
        /** Message key. */
        val messageKey: String,
        /** Detail message. */
        val detail: String? = null,
    ) : TorrentsServerState

    /** Server answers `/echo`. */
    data class Running(
        /** Version. */
        val version: String,
        /** Whether kmovie manages the container. */
        val managed: Boolean,
    ) : TorrentsServerState

    /** The server will not start without an action from the user. */
    data class Failed(
        /** Message key. */
        val messageKey: String,
        /** Detail message. */
        val detail: String? = null,
    ) : TorrentsServerState
}
