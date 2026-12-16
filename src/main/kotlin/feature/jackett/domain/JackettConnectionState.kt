package com.github.korurg.feature.jackett.domain

/** Lifecycle of one Jackett connection, shown in the settings list. */
sealed interface JackettConnectionState {
    data object Idle : JackettConnectionState

    data class Preparing(val messageKey: String, val detail: String? = null) : JackettConnectionState

    data class Running(val detail: String? = null) : JackettConnectionState

    data class Failed(val messageKey: String, val detail: String? = null) : JackettConnectionState
}
