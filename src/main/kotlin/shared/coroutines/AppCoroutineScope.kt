package com.github.korurg.shared.coroutines

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Application-wide scope on an injectable IO dispatcher. */
class AppCoroutineScope(ioDispatcher: CoroutineDispatcher = Dispatchers.IO) :
    CoroutineScope by CoroutineScope(SupervisorJob() + ioDispatcher)
