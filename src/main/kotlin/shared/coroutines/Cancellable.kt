package com.github.korurg.shared.coroutines

import kotlinx.coroutines.CancellationException

/**
 * `runCatching` that lets coroutine cancellation through.
 *
 * `runCatching` catches `Throwable`, so a cancelled coroutine looks like a failure:
 * the caller turns it into `null` or an empty list and then keeps working on IO after
 * the screen (or the whole title) has gone. Cancellation must keep propagating, and
 * only a real error becomes [Result.failure].
 */
suspend fun <T> runCatchingCancellable(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (ignored: Throwable) {
    Result.failure(ignored)
}

/**
 * `catch (e: Exception)` that does not swallow cancellation.
 *
 * Written as a reusable rethrow so every client can make it the first clause without
 * repeating the reasoning.
 */
fun rethrowIfCancellation(e: Throwable) {
    if (e is CancellationException) throw e
}
