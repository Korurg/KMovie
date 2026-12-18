package com.github.korurg.shared.coroutines

import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

private val logger = KotlinLogging.logger {}

/** Application-wide scope on an injectable IO dispatcher. */
class AppCoroutineScope(ioDispatcher: CoroutineDispatcher = Dispatchers.IO) :
    CoroutineScope by CoroutineScope(
        SupervisorJob() + ioDispatcher + CoroutineExceptionHandler { _, error ->
            logger.error(error) { "app: uncaught coroutine exception" }
        },
    )
