package com.github.korurg.integration.feature.collection

import com.github.korurg.feature.playback.PlaybackService
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.feature.torrserver.domain.TorrServerState
import com.github.korurg.shared.playback.PlaybackRequest
import kotlinx.coroutines.flow.StateFlow
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

/** Records playback requests and can fail the next call with [failure]. */
internal class RecordingPlayback {
    val requests = mutableListOf<PlaybackRequest>()
    var failure: Throwable? = null
    val service: PlaybackService = mock {
        on { play(any()) } doAnswer { invocation ->
            failure?.let { throw it }
            requests += invocation.getArgument<PlaybackRequest>(0)
        }
    }
}

/** TorrServer service mock that exposes the given lifecycle state flow. */
internal fun torrServerService(state: StateFlow<TorrServerState>): TorrServerService = mock {
    on { this.state } doReturn state
}
