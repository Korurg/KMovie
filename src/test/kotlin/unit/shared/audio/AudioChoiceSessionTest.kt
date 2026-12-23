package com.github.korurg.unit.shared.audio

import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.audio.AudioChoiceSession
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.unit.shared.coroutines.testDefaultDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AudioChoiceSessionTest {

    private fun option(id: Long, name: String) = AudioOption(
        studioId = id,
        displayName = name,
        rating = 0,
        audioTrackIndex = null,
        matchedName = name,
    )

    @Test
    fun `answer returns the picked option and clears the dialog`() = runBlocking {
        val published = Collections.synchronizedList(mutableListOf<AudioChoiceRequest?>())
        val shown = CompletableDeferred<Unit>()
        val session = AudioChoiceSession { request ->
            published += request
            if (request != null) shown.complete(Unit)
        }
        val first = option(1, "Дубляж")
        val request = AudioChoiceRequest(listOf(first), canRememberForSeason = true)

        val result = async(testDefaultDispatcher()) { session.await(request) }
        withTimeout(5_000) { shown.await() }

        assertTrue(session.answer(AudioChoiceResult(first, rememberForSeason = true)))
        assertEquals(AudioChoiceResult(first, rememberForSeason = true), result.await())
        assertEquals(listOf(request, null), published)
    }

    @Test
    fun `a new choice replaces the pending dialog and clears only itself`() = runBlocking {
        val first = option(1, "Первый")
        val second = option(2, "Второй")
        val firstRequest = AudioChoiceRequest(listOf(first))
        val secondRequest = AudioChoiceRequest(listOf(second))
        val firstShown = CompletableDeferred<Unit>()
        val secondShown = CompletableDeferred<Unit>()
        val session = AudioChoiceSession { request ->
            when (request?.options?.singleOrNull()?.displayName) {
                first.displayName -> firstShown.complete(Unit)
                second.displayName -> secondShown.complete(Unit)
            }
        }

        val firstChoice = async(testDefaultDispatcher()) { session.await(firstRequest) }
        withTimeout(5_000) { firstShown.await() }
        val secondChoice = async(testDefaultDispatcher()) { session.await(secondRequest) }
        withTimeout(5_000) { secondShown.await() }

        assertNull(firstChoice.await())
        assertTrue(session.answer(AudioChoiceResult(second)))
        assertEquals(AudioChoiceResult(second), secondChoice.await())
        assertFalse(session.answer(AudioChoiceResult(first)))
    }

    @Test
    fun `cancel releases the waiter with null`() = runBlocking {
        val shown = CompletableDeferred<Unit>()
        val option = option(1, "Дубляж")
        val request = AudioChoiceRequest(listOf(option))
        val session = AudioChoiceSession { current -> if (current != null) shown.complete(Unit) }

        val choice = async(testDefaultDispatcher()) { session.await(request) }
        withTimeout(5_000) { shown.await() }

        session.cancel()
        assertNull(choice.await())
        assertFalse(session.answer(AudioChoiceResult(option)))
    }

    @Test
    fun `cancel during publication does not leave stale options shown`() {
        val first = AudioChoiceRequest(listOf(option(1, "Первый")))
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val published = Collections.synchronizedList(mutableListOf<AudioChoiceRequest?>())
        val session = AudioChoiceSession { request ->
            if (request === first) {
                entered.countDown()
                release.await(5, TimeUnit.SECONDS)
            }
            published += request
        }

        val waiter = thread(start = false, name = "audio-wait") { runBlocking { session.await(first) } }
        waiter.start()
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        val canceller = thread(start = false, name = "audio-cancel") { session.cancel() }
        canceller.start()
        release.countDown()
        waiter.join(5_000)
        canceller.join(5_000)

        assertFalse(waiter.isAlive)
        assertFalse(canceller.isAlive)
        assertEquals(2, published.size)
        assertNull(published.last(), "a stale options callback must not overwrite the cancel")
    }
}
