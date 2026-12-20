package com.github.korurg.feature.jackett.domain

/** Keeps the user's saved order and appends newly discovered indexers at the end. */
fun mergeIndexerOrder(existing: List<String>, availableIds: List<String>): List<String> {
    val available = availableIds.distinct()
    val kept = existing.filter { it in available }.distinct()
    return kept + available.filterNot { it in kept }
}

fun withIndexerPriority(connection: JackettConnectionUi, priority: IndexerPriorityUi): JackettConnectionUi =
    when (connection) {
        is JackettConnectionUi.Remote -> connection.copy(indexerPriority = priority)
        is JackettConnectionUi.Docker -> connection.copy(indexerPriority = priority)
    }

fun moveIndexerUp(order: List<String>, id: String): List<String> {
    val index = order.indexOf(id)
    if (index <= 0) return order
    return order.toMutableList().apply { add(index - 1, removeAt(index)) }
}

fun moveIndexerDown(order: List<String>, id: String): List<String> {
    val index = order.indexOf(id)
    if (index < 0 || index >= order.lastIndex) return order
    return order.toMutableList().apply { add(index + 1, removeAt(index)) }
}

fun moveIndexerToFirst(order: List<String>, id: String): List<String> = moveIndexerTo(order, id, 0)

fun moveIndexerToLast(order: List<String>, id: String): List<String> = moveIndexerTo(order, id, order.lastIndex)

fun moveIndexerTo(order: List<String>, id: String, targetIndex: Int): List<String> {
    val index = order.indexOf(id)
    if (index < 0 || order.isEmpty()) return order
    val target = targetIndex.coerceIn(0, order.lastIndex)
    if (index == target) return order
    return order.toMutableList().apply { add(target, removeAt(index)) }
}
