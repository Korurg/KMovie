package com.github.korurg.database

import org.babyfish.jimmer.sql.ast.mutation.SaveMode
import org.babyfish.jimmer.sql.kt.KSqlClient

/**
 * Saves [draft] as an update of [existing], or inserts it when there is nothing to
 * update.
 *
 * Jimmer refuses the default `save` for an entity that has neither an id nor a
 * business key, and the library tables are keyed by generated ids on purpose: a
 * title's identity is its external id in another table, not a column of its own. The
 * insert-only mode states the same intent explicitly and returns the stored row.
 */
internal fun <E : Any> KSqlClient.saveOrInsert(existing: E?, draft: E): E = if (existing == null) {
    save(draft, SaveMode.INSERT_ONLY).modifiedEntity
} else {
    save(draft).modifiedEntity
}

/**
 * Saves a batch in which [isExisting] decides per row whether it is an update or an
 * insert, and returns the stored rows.
 *
 * Jimmer cannot tell the two apart by itself: a draft without a generated id is not
 * an upsert candidate, and the episode table's identity is its natural key, which the
 * caller resolves against the rows it has just read. The split is explicit here.
 */
internal fun <E : Any> KSqlClient.saveMixedBatch(
    drafts: List<E>,
    isExisting: (E) -> Boolean,
): List<E> {
    val updates = drafts.filter(isExisting)
    val inserts = drafts.filterNot(isExisting)
    val saved = mutableListOf<E>()
    if (updates.isNotEmpty()) saved += saveEntities(updates).items.map { it.modifiedEntity }
    if (inserts.isNotEmpty()) saved += saveEntities(inserts, SaveMode.INSERT_ONLY).items.map { it.modifiedEntity }
    return saved
}
