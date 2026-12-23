package com.github.korurg.database

import com.github.korurg.database.domain.application.AudioStudioAliasesRecord
import com.github.korurg.database.domain.application.AudioStudioRecord
import com.github.korurg.database.domain.application.DEFAULT_AUDIO_STUDIO_RATING
import com.github.korurg.database.domain.application.MAX_AUDIO_STUDIO_RATING
import com.github.korurg.database.domain.application.MIN_AUDIO_STUDIO_RATING
import com.github.korurg.database.domain.application.StudioAliasRecord
import com.github.korurg.database.entity.application.AudioStudio
import com.github.korurg.database.entity.application.StudioAlias
import com.github.korurg.database.entity.application.canonicalName
import com.github.korurg.database.entity.application.id
import com.github.korurg.database.entity.application.normalizedKey
import com.github.korurg.database.entity.application.rating
import com.github.korurg.database.entity.application.studio
import com.github.korurg.database.mapper.toRecord
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.asc
import org.babyfish.jimmer.sql.kt.ast.expression.desc
import org.babyfish.jimmer.sql.kt.ast.expression.eq

/**
 * Dubbing studios and their name variants.
 *
 * Lookup is by normalized alias: a spelling the user ever saw for a studio is
 * remembered, so the next release, the probe title or the VLC stream description
 * naming the same studio finds the same row.
 */
class AudioStudioRepository(private val sql: KSqlClient) {

    /** The studio that owns [normalizedKey] as an alias, if any. */
    fun findByNormalizedKey(normalizedKey: String): AudioStudioRecord? {
        val alias = sql.createQuery(StudioAlias::class) {
            where(table.normalizedKey eq normalizedKey)
            select(table)
        }.fetchOneOrNull() ?: return null
        return findById(alias.studio.id)
    }

    /** The studio by its id. */
    fun findById(id: Long): AudioStudioRecord? = sql.createQuery(AudioStudio::class) {
        where(table.id eq id)
        select(table)
    }.fetchOneOrNull()?.toRecord()

    /** Every alias row, for fuzzy matching; the studio count stays small. */
    fun allAliases(): List<StudioAliasRecord> = sql.createQuery(StudioAlias::class) {
        select(table)
    }.execute().map { it.toRecord() }

    /** Every studio, most wanted first, then by name. */
    fun all(): List<AudioStudioRecord> = sql.createQuery(AudioStudio::class) {
        orderBy(table.rating.desc(), table.canonicalName.asc())
        select(table)
    }.execute().map { it.toRecord() }

    /** Every studio with its aliases, for the settings page. */
    fun allWithAliases(): List<AudioStudioAliasesRecord> {
        val aliasesByStudio = allAliases().groupBy { it.studioId }
        return all().map { studio ->
            AudioStudioAliasesRecord(
                studio = studio,
                aliases = aliasesByStudio[studio.id].orEmpty().sortedBy { it.alias.lowercase() },
            )
        }
    }

    /** Creates a studio together with its first alias; the caller reuses [findByNormalizedKey] first. */
    fun createStudio(
        canonicalName: String,
        normalizedKey: String,
        rating: Int = DEFAULT_AUDIO_STUDIO_RATING,
    ): AudioStudioRecord {
        val now = System.currentTimeMillis()
        val studio = sql.save(
            AudioStudio {
                this.canonicalName = canonicalName
                this.rating = rating.coerceIn(MIN_AUDIO_STUDIO_RATING, MAX_AUDIO_STUDIO_RATING)
                createdAt = now
                updatedAt = now
            },
        ).modifiedEntity
        addAlias(studio.id, canonicalName, normalizedKey)
        return checkNotNull(findById(studio.id))
    }

    /** Renames the studio; aliases stay on it. */
    fun renameStudio(studioId: Long, canonicalName: String): AudioStudioRecord? {
        val existing = findById(studioId) ?: return null
        sql.save(
            AudioStudio {
                id = studioId
                this.canonicalName = canonicalName
                rating = existing.rating
                createdAt = existing.createdAt
                updatedAt = System.currentTimeMillis()
            },
        )
        return findById(studioId)
    }

    /** Adds [alias] to a studio, rewriting its spelling when the key already belongs to it. */
    fun addAlias(studioId: Long, alias: String, normalizedKey: String) {
        val existing = sql.createQuery(StudioAlias::class) {
            where(table.studio.id eq studioId)
            where(table.normalizedKey eq normalizedKey)
            select(table)
        }.fetchOneOrNull()
        if (existing != null && existing.alias == alias) return
        sql.save(
            StudioAlias {
                existing?.let { id = it.id }
                studio { id = studioId }
                this.alias = alias
                this.normalizedKey = normalizedKey
            },
        )
    }

    /** Removes one alias of a studio; returns whether the row existed. */
    fun deleteAlias(studioId: Long, normalizedKey: String): Boolean = sql.createDelete(StudioAlias::class) {
        where(table.studio.id eq studioId)
        where(table.normalizedKey eq normalizedKey)
    }.execute() > 0

    /** Removes the studio and its aliases; preferences cascade in the database. */
    fun deleteStudio(studioId: Long): Boolean = sql.transaction {
        sql.createDelete(StudioAlias::class) {
            where(table.studio.id eq studioId)
        }.execute()
        sql.createDelete(AudioStudio::class) {
            where(table.id eq studioId)
        }.execute() > 0
    }

    /** Stores the user's priority for a studio; values outside 1..5 are clamped. */
    fun setRating(studioId: Long, rating: Int): AudioStudioRecord? {
        val existing = findById(studioId) ?: return null
        sql.save(
            AudioStudio {
                id = studioId
                this.canonicalName = existing.canonicalName
                this.rating = rating.coerceIn(MIN_AUDIO_STUDIO_RATING, MAX_AUDIO_STUDIO_RATING)
                createdAt = existing.createdAt
                updatedAt = System.currentTimeMillis()
            },
        )
        return findById(studioId)
    }
}
