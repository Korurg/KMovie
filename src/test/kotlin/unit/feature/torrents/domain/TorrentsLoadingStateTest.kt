package com.github.korurg.unit.feature.torrents.domain

import com.github.korurg.feature.torrents.domain.TorrentsLoadingState
import com.github.korurg.feature.torrents.domain.TorrentsServerState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TorrentsLoadingStateTest {

    private val running = TorrentsServerState.Running("1.0", managed = true)
    private val preparing = TorrentsServerState.Preparing("torrServerStarting")
    private val failed = TorrentsServerState.Failed("torrServerStartFailed")

    @Test
    fun `loading while the first list has not arrived even on a running server`() {
        val state = TorrentsLoadingState()

        assertTrue(state.isLoading(running))
    }

    @Test
    fun `loading stops after the first list response`() {
        val state = TorrentsLoadingState()

        state.onInitialListFinished()

        assertFalse(state.isLoading(running))
    }

    @Test
    fun `loading stops after the first failed list request`() {
        val state = TorrentsLoadingState()

        state.onInitialListFinished()

        assertFalse(state.isLoading(failed))
    }

    @Test
    fun `repeated finished polls do not turn loading back on`() {
        val state = TorrentsLoadingState()

        state.onInitialListFinished()
        state.onInitialListFinished()

        assertFalse(state.isLoading(running))
    }

    @Test
    fun `loading stays on while the server is idle or preparing`() {
        val state = TorrentsLoadingState()

        state.onInitialListFinished()

        assertTrue(state.isLoading(TorrentsServerState.Idle))
        assertTrue(state.isLoading(preparing))
    }
}
