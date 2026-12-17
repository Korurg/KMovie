package com.github.korurg.feature.jackett.ui

import com.github.korurg.configuration.model.DockerJackettConnection
import com.github.korurg.configuration.model.IndexerPriorityConfig
import com.github.korurg.configuration.model.JackettConnection
import com.github.korurg.configuration.model.RemoteJackettInstance

fun JackettConnections.withIndexerPriority(
    connection: JackettConnection,
    priority: IndexerPriorityConfig,
): JackettConnection = when (connection) {
    is RemoteJackettInstance -> connection.copy(indexerPriority = priority)
    is DockerJackettConnection -> connection.copy(indexerPriority = priority)
}

/** Keeps the user's saved order and appends newly discovered indexers at the end. */
fun JackettConnections.mergeIndexerOrder(existing: List<String>, availableIds: List<String>): List<String> {
    val available = availableIds.distinct()
    val kept = existing.filter { it in available }.distinct()
    return kept + available.filterNot { it in kept }
}

fun JackettConnections.moveIndexerUp(order: List<String>, id: String): List<String> {
    val index = order.indexOf(id)
    if (index <= 0) return order
    return order.toMutableList().apply { add(index - 1, removeAt(index)) }
}

fun JackettConnections.moveIndexerDown(order: List<String>, id: String): List<String> {
    val index = order.indexOf(id)
    if (index < 0 || index >= order.lastIndex) return order
    return order.toMutableList().apply { add(index + 1, removeAt(index)) }
}

fun JackettConnections.moveIndexerToFirst(order: List<String>, id: String): List<String> = moveIndexerTo(order, id, 0)

fun JackettConnections.moveIndexerToLast(order: List<String>, id: String): List<String> =
    moveIndexerTo(order, id, order.lastIndex)

fun JackettConnections.moveIndexerTo(order: List<String>, id: String, targetIndex: Int): List<String> {
    val index = order.indexOf(id)
    if (index < 0 || order.isEmpty()) return order
    val target = targetIndex.coerceIn(0, order.lastIndex)
    if (index == target) return order
    return order.toMutableList().apply { add(target, removeAt(index)) }
}

fun JackettConnections.moveTo(
    connections: List<JackettConnection>,
    id: String,
    targetIndex: Int,
): List<JackettConnection> {
    val index = connections.indexOfFirst { it.id == id }
    if (index < 0 || connections.isEmpty()) return connections
    val target = targetIndex.coerceIn(0, connections.lastIndex)
    if (index == target) return connections
    return connections.toMutableList().apply { add(target, removeAt(index)) }
}
