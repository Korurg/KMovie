package com.github.korurg.shared.audio

import kotlinx.coroutines.CompletableDeferred

/**
 * One pending audio-choice handshake shared by search, title card and any watch flow.
 *
 * [await] suspends until a dialog answers through [answer] or [cancel]; starting a new
 * choice dismisses the previous one. [onPendingChanged] publishes the question currently
 * shown, or `null` when no dialog is waiting, so each holder only maps it to its state.
 */
class AudioChoiceSession(private val onPendingChanged: (AudioChoiceRequest?) -> Unit) {
    private val lock = Any()
    private var pending: CompletableDeferred<AudioChoiceResult?>? = null

    suspend fun await(request: AudioChoiceRequest): AudioChoiceResult? {
        val answer = CompletableDeferred<AudioChoiceResult?>()
        val previous = synchronized(lock) {
            val previous = pending
            pending = answer
            onPendingChanged(request)
            previous
        }
        previous?.complete(null)
        return try {
            answer.await()
        } finally {
            synchronized(lock) {
                if (pending === answer) {
                    pending = null
                    onPendingChanged(null)
                }
            }
        }
    }

    /** Answers the waiting dialog with [result], or cancels it with `null`. */
    fun answer(result: AudioChoiceResult?): Boolean {
        val current = synchronized(lock) {
            val current = pending ?: return false
            pending = null
            onPendingChanged(null)
            current
        }
        current.complete(result)
        return true
    }

    /** Dismisses the waiting dialog, if any. */
    fun cancel() {
        answer(null)
    }
}
