package com.github.korurg.feature.audio.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.github.korurg.feature.audio.domain.AudioOption
import kotlinx.coroutines.CompletableDeferred

/**
 * The first-watch dubbing choice, hoisted state.
 *
 * [pick] is awaited by the watch coroutine until the dialog answers: a tap on
 * a row picks it, dismissing the dialog answers with null (play with whatever
 * the player defaults to). Both answers clear the pending dialog, so a screen
 * that navigates away mid-choice cannot leave one behind.
 */
class AudioPicker {
    /** Pending. */
    var pending: PendingAudio? by mutableStateOf(null)
        private set

    suspend fun pick(options: List<AudioOption>): AudioOption? {
        val answer = CompletableDeferred<AudioOption?>()
        pending = PendingAudio(options) { chosen -> answer.complete(chosen) }
        return try {
            answer.await()
        } finally {
            pending = null
        }
    }

    /** Answers the pending choice; called by the dialog on a tap or a dismiss. */
    fun deliver(chosen: AudioOption?) {
        pending?.onDone(chosen)
    }
}

@Composable
fun rememberAudioPicker(): AudioPicker = remember { AudioPicker() }
