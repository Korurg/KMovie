package com.github.korurg.feature.jackett.docker

import com.github.korurg.feature.jackett.JackettDockerService
import com.github.korurg.feature.jackett.domain.JackettConnectionState
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

private val logger = KotlinLogging.logger {}

/** Shared lifecycle states of Jackett and FlareSolverr containers. */
internal class JackettDockerStatesService {
    private val statesFlow = MutableStateFlow<Map<String, JackettConnectionState>>(emptyMap())

    /** Current states. */
    val states: StateFlow<Map<String, JackettConnectionState>> = statesFlow.asStateFlow()

    /** State of one connection. */
    fun stateOf(connectionId: String): JackettConnectionState =
        statesFlow.value[connectionId] ?: JackettConnectionState.Idle

    /** Publishes the state of one connection. */
    fun publish(connectionId: String, state: JackettConnectionState) {
        statesFlow.update { it + (connectionId to state) }
    }

    /** Logs a failure at the expected or unexpected level. */
    fun logFailure(error: Throwable, message: String) {
        if (JackettDockerService.isExpectedFailure(error)) {
            logger.warn(error) { message }
        } else {
            logger.error(error) { message }
        }
    }
}
