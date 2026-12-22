package com.github.korurg.database

import com.github.korurg.database.domain.application.TitleStatusRecord
import com.github.korurg.database.entity.application.TitleStatusEntity
import com.github.korurg.database.entity.application.titleId
import com.github.korurg.database.mapper.toRecord
import com.github.korurg.shared.status.TitleStatus
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * Collection statuses and favourite marks of titles.
 *
 * One row per marked title, keyed by the title id. Setting a status keeps the
 * favourite mark and setting the favourite mark keeps the status; removing the last
 * remaining mark deletes the row.
 */
class TitleStatusRepository(private val sql: KSqlClient) {

    /** Status row of [titleId], or `null` when the title is not marked. */
    fun find(titleId: Long): TitleStatusRecord? = entity(titleId)?.toRecord()

    /** Status rows of the listed titles, keyed by title id. */
    fun findAll(titleIds: Collection<Long>): Map<Long, TitleStatusRecord> {
        if (titleIds.isEmpty()) return emptyMap()
        return sql.createQuery(TitleStatusEntity::class) {
            where(table.titleId valueIn titleIds)
            select(table)
        }.execute().map { it.toRecord() }.associateBy { it.titleId }
    }

    /** Every marked title, ordered by title id. */
    fun all(): List<TitleStatusRecord> = sql.createQuery(TitleStatusEntity::class) {
        select(table)
    }.execute().map { it.toRecord() }.sortedBy { it.titleId }

    /** Sets [status] of [titleId], keeping its favourite mark. */
    fun setStatus(titleId: Long, status: TitleStatus, now: Long = System.currentTimeMillis()): TitleStatusRecord {
        val existing = entity(titleId)
        val draft = TitleStatusEntity {
            this.titleId = titleId
            this.status = status
            favorite = existing?.favorite ?: false
            updatedAt = now
        }
        sql.saveOrInsert(existing, draft)
        return checkNotNull(entity(titleId)) { "title status of $titleId is missing after save" }.toRecord()
    }

    /** Sets [status] of [titleId] only when no status is stored yet. */
    fun setStatusIfAbsent(
        titleId: Long,
        status: TitleStatus,
        now: Long = System.currentTimeMillis(),
    ): TitleStatusRecord = sql.transaction {
        val existing = entity(titleId)
        if (existing?.status != null) {
            existing.toRecord()
        } else {
            val draft = TitleStatusEntity {
                this.titleId = titleId
                this.status = status
                favorite = existing?.favorite ?: false
                updatedAt = now
            }
            sql.saveOrInsert(existing, draft)
            checkNotNull(entity(titleId)) { "title status of $titleId is missing after save" }.toRecord()
        }
    }

    /**
     * Sets or clears the favourite mark of [titleId], keeping its status.
     *
     * Returns the stored row, or `null` when the title has neither a status nor
     * the favourite mark any more and the row was removed.
     */
    fun setFavorite(titleId: Long, favorite: Boolean, now: Long = System.currentTimeMillis()): TitleStatusRecord? {
        val existing = entity(titleId)
        if (existing == null && !favorite) return null
        if (!favorite && existing?.status == null) {
            sql.createDelete(TitleStatusEntity::class) {
                where(table.titleId eq titleId)
            }.execute()
            return null
        }
        val draft = TitleStatusEntity {
            this.titleId = titleId
            status = existing?.status
            this.favorite = favorite
            updatedAt = now
        }
        sql.saveOrInsert(existing, draft)
        return checkNotNull(entity(titleId)) { "title status of $titleId is missing after favorite update" }.toRecord()
    }

    private fun entity(titleId: Long): TitleStatusEntity? = sql.createQuery(TitleStatusEntity::class) {
        where(table.titleId eq titleId)
        select(table)
    }.fetchOneOrNull()
}
