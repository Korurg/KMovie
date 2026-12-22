package com.github.korurg.shared.audio

import kotlinx.coroutines.CompletableDeferred

/**
 * One pending audio-choice handshake shared by search, title card and any watch flow.
 *
 * [await] suspends until a dialog answers through [answer] or [cancel]; starting a new
 * choice dismisses the previous one. [onPendingChanged] publishes the options currently
 * shown, or `null` when no dialog is waiting, so each holder only maps it to its state.
 */
class AudioChoiceSession(private val onPendingChanged: (List<AudioOption>?) -> Unit) {
    private val lock = Any()
    private var pending: CompletableDeferred<AudioOption?>? = null

    suspend fun await(options: List<AudioOption>): AudioOption? {
        val answer = CompletableDeferred<AudioOption?>()
        val previous = synchronized(lock) {
            val previous = pending
            pending = answer
            onPendingChanged(options)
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

    /** Answers the waiting dialog with [option], or cancels it with `null`. */
    fun answer(option: AudioOption?): Boolean {
        val current = synchronized(lock) {
            val current = pending ?: return false
            pending = null
            onPendingChanged(null)
            current
        }
        current.complete(option)
        return true
    }

    /** Dismisses the waiting dialog, if any. */
    fun cancel() {
        answer(null)
    }
}
