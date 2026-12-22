package com.github.korurg.feature.collection.domain

/** One slice of a collection section and the section totals. */
internal data class CollectionPage(
    val items: List<CollectionItem>,
    val total: Int,
    val counts: Map<CollectionSection, Int>,
    val hasMore: Boolean,
)
