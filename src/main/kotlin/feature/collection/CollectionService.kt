package com.github.korurg.feature.collection

import com.github.korurg.feature.collection.domain.CollectionItem
import com.github.korurg.feature.collection.domain.CollectionPage
import com.github.korurg.feature.collection.domain.CollectionQuery
import com.github.korurg.feature.collection.domain.CollectionSection
import com.github.korurg.feature.collection.domain.comparator
import com.github.korurg.feature.collection.domain.matches
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Reads the collection screen from the local database.
 *
 * History ownership, status backfill and item assembly live in their own services;
 * this facade runs the scenario and selects the requested section slice. Reading needs
 * no network; a database failure yields `null` after logging once at this boundary.
 */
internal class CollectionService(
    private val historyService: CollectionHistoryService,
    private val backfillService: CollectionBackfillService,
    private val itemService: CollectionItemService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Loads one section slice; `null` when the database read or status backfill failed. */
    suspend fun load(query: CollectionQuery): CollectionPage? = withContext(ioDispatcher) {
        runCatchingCancellable { readPage(query) }
            .onFailure { logger.error(it) { "collection: cannot load collection" } }
            .getOrNull()
    }

    private suspend fun readPage(query: CollectionQuery): CollectionPage {
        val history = historyService.loadByTitle()
        val statuses = backfillService.initialize(history)
        val items = itemService.load(history, statuses)
        return pageOf(query, items)
    }

    private fun pageOf(query: CollectionQuery, items: List<CollectionItem>): CollectionPage {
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
}
