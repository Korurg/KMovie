package com.github.korurg.feature.jackett

import com.github.korurg.feature.jackett.domain.JackettConnectionState
import kotlinx.coroutines.flow.update

internal fun JackettDockerService.publish(connectionId: String, state: JackettConnectionState) {
    statesFlow.update { it + (connectionId to state) }
}
