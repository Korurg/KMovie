package com.github.korurg.feature.torrserver.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Keys that are being added right now, one torrent link each.
 *
 * The state is a set and every change is an atomic `update`: read-modify-write through
 * `value += key` loses an entry when two adds start at the same time, and the double
 * click guard then lets the second one through.
 */
class InProgress {
    private val state = MutableStateFlow<Set<String>>(emptySet())

    /** Current keys. */
    val keys: StateFlow<Set<String>> = state.asStateFlow()

    operator fun contains(key: String): Boolean = key in state.value

    fun add(key: String) = state.update { it + key }

    fun remove(key: String) = state.update { it - key }
}
