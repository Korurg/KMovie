package com.github.korurg.unit.shared.coroutines

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Test dispatcher resolved through a default parameter, where detekt accepts it. */
internal fun testIoDispatcher(dispatcher: CoroutineDispatcher = Dispatchers.IO): CoroutineDispatcher = dispatcher

/** Test dispatcher resolved through a default parameter, where detekt accepts it. */
internal fun testDefaultDispatcher(dispatcher: CoroutineDispatcher = Dispatchers.Default): CoroutineDispatcher =
    dispatcher

/** Test dispatcher resolved through a default parameter, where detekt accepts it. */
internal fun testUnconfinedDispatcher(dispatcher: CoroutineDispatcher = Dispatchers.Unconfined): CoroutineDispatcher =
    dispatcher
