package com.github.korurg.unit.feature.torrserver.domain

import com.github.korurg.feature.torrserver.domain.InProgress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The double-click guard is a set changed from several coroutines; the old
 * read-modify-write lost entries, so two clicks on the same release both went through.
 */
class InProgressTest {

    @Test
    fun `a key is visible while it is being added`() {
        val inProgress = InProgress()

        inProgress.add("magnet:dune")

        assertTrue("magnet:dune" in inProgress)
        inProgress.remove("magnet:dune")
        assertFalse("magnet:dune" in inProgress)
    }

    @Test
    fun `parallel adds keep every key`() {
        val inProgress = InProgress()
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(16)
        repeat(128) { index ->
            pool.submit {
                start.await()
                inProgress.add("link-$index")
            }
        }
        start.countDown()
        pool.shutdown()
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS))

        assertEquals(128, inProgress.keys.value.size)
    }

    @Test
    fun `removing one key leaves the others`() {
        val inProgress = InProgress()
        inProgress.add("dune")
        inProgress.add("arrival")

        inProgress.remove("dune")

        assertEquals(setOf("arrival"), inProgress.keys.value)
    }
}
