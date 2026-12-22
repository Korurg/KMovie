package com.github.korurg.feature.collection.domain

/** A section selection with search text, date order and paging. */
internal data class CollectionQuery(
    val section: CollectionSection = CollectionSection.WATCHING,
    val query: String = "",
    val sort: CollectionSort = CollectionSort.NEWEST,
    val limit: Int = 20,
    val offset: Int = 0,
)

/** Whether [item] matches the section and search text of this query. */
internal fun CollectionQuery.matches(item: CollectionItem): Boolean {
    if (!section.contains(item)) return false
    val needle = query.trim()
    return needle.isEmpty() || item.name.contains(needle, ignoreCase = true)
}

/** Activity date comparator of this query, deterministic by title id on equal dates. */
internal fun CollectionQuery.comparator(): Comparator<CollectionItem> = when (sort) {
    CollectionSort.NEWEST -> compareByDescending<CollectionItem> { it.lastActivityAt }.thenBy { it.titleId }
    CollectionSort.OLDEST -> compareBy<CollectionItem> { it.lastActivityAt }.thenBy { it.titleId }
}
