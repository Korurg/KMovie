package com.github.korurg.feature.jackett.domain

/** Lifecycle of one Jackett connection, shown in the settings list. */
sealed interface JackettConnectionState {
    data object Idle : JackettConnectionState

    data class Preparing(
        /** Message key. */
        val messageKey: String,
        /** Detail message. */
        val detail: String? = null,
    ) : JackettConnectionState

    data class Running(
        /** Detail message. */
        val detail: String? = null,
    ) : JackettConnectionState

    data class Failed(
        /** Message key. */
        val messageKey: String,
        /** Detail message. */
        val detail: String? = null,
    ) : JackettConnectionState
}
