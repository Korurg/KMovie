package com.github.korurg.feature.collection.mapper

import com.github.korurg.feature.collection.domain.CollectionItem
import com.github.korurg.feature.collection.domain.CollectionPage
import com.github.korurg.feature.collection.domain.CollectionQuery
import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.feature.collection.domain.comparator
import com.github.korurg.feature.collection.domain.matches

/** Selects the requested section, search, order and page slice with whole-section counts. */
internal fun collectionPage(query: CollectionQuery, items: List<CollectionItem>): CollectionPage {
    val counts = CollectionSection.entries.associateWith { section ->
        items.count { section.contains(it) }
    }
    val matching = items.filter { query.matches(it) }.sortedWith(query.comparator())
    val offset = query.offset.coerceAtLeast(0)
    val slice = matching.drop(offset).take(query.limit.coerceAtLeast(0))
    return CollectionPage(
        items = slice,
        total = matching.size,
        counts = counts,
        hasMore = offset + slice.size < matching.size,
    )
}
