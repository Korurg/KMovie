package com.github.korurg.shared.error

/** Finds the first cause of type [T] in this throwable chain, including the throwable itself. */
inline fun <reified T : Throwable> Throwable.findCause(): T? =
    generateSequence(this) { it.cause }.filterIsInstance<T>().firstOrNull()
