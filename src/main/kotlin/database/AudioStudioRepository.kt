package com.github.korurg.database

import com.github.korurg.database.entity.AudioStudio
import com.github.korurg.database.entity.StudioAlias
import com.github.korurg.database.entity.canonicalName
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.normalizedKey
import com.github.korurg.database.entity.rating
import com.github.korurg.database.entity.studio
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.asc
import org.babyfish.jimmer.sql.kt.ast.expression.desc
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * Dubbing studios and their name variants.
 *
 * Lookup is by normalized alias: a spelling the user ever saw for a studio is
 * remembered, so the next release, the probe title or the VLC stream description
 * naming the same studio finds the same row.
 */
class AudioStudioRepository(private val sql: KSqlClient) {

    /** The studio that owns [normalizedKey] as an alias, if any. */
    fun findByNormalizedKey(normalizedKey: String): AudioStudio? {
        val alias = sql.createQuery(StudioAlias::class) {
            where(table.normalizedKey eq normalizedKey)
            select(table)
        }.fetchOneOrNull() ?: return null
        return findById(alias.studio.id)
    }

    /** Every alias row whose normalized key equals one of [keys]. */
    fun aliasesByNormalizedKeys(keys: Collection<String>): List<StudioAlias> {
        if (keys.isEmpty()) return emptyList()
        val wanted = keys.toSet()
        return sql.createQuery(StudioAlias::class) {
            where(table.normalizedKey.valueIn(wanted))
            select(table)
        }.execute()
    }

    fun findById(id: Long): AudioStudio? = sql.createQuery(AudioStudio::class) {
        where(table.id eq id)
        select(table)
    }.fetchOneOrNull()

    /** Every alias row, for fuzzy matching; the studio count stays small. */
    fun allAliases(): List<StudioAlias> = sql.createQuery(StudioAlias::class) {
        select(table)
    }.execute()

    /** Every studio, most wanted first, then by name. */
    fun all(): List<AudioStudio> = sql.createQuery(AudioStudio::class) {
        orderBy(table.rating.desc(), table.canonicalName.asc())
        select(table)
    }.execute()

    /** Creates a studio together with its first alias; the caller reuses [findByNormalizedKey] first. */
    fun createStudio(canonicalName: String, normalizedKey: String, rating: Int = DEFAULT_RATING): AudioStudio {
        val now = System.currentTimeMillis()
        val studio = sql.save(
            AudioStudio {
                this.canonicalName = canonicalName
                this.rating = rating.coerceIn(MIN_RATING, MAX_RATING)
                createdAt = now
                updatedAt = now
            }
        ).modifiedEntity
        addAlias(studio.id, canonicalName, normalizedKey)
        return findById(studio.id) ?: studio
    }

    /** Adds [alias] to a studio unless that studio already owns its normalized key. */
    fun addAlias(studioId: Long, alias: String, normalizedKey: String) {
        val existing = sql.createQuery(StudioAlias::class) {
            where(table.studio.id eq studioId)
            where(table.normalizedKey eq normalizedKey)
            select(table)
        }.fetchOneOrNull()
        if (existing != null) return
        sql.save(
            StudioAlias {
                studio { id = studioId }
                this.alias = alias
                this.normalizedKey = normalizedKey
            }
        )
    }

    /** Stores the user's priority for a studio; values outside 1..5 are clamped. */
    fun setRating(studioId: Long, rating: Int): AudioStudio? {
        val existing = findById(studioId) ?: return null
        return sql.save(
            AudioStudio {
                id = studioId
                this.canonicalName = existing.canonicalName
                this.rating = rating.coerceIn(MIN_RATING, MAX_RATING)
                createdAt = existing.createdAt
                updatedAt = System.currentTimeMillis()
            }
        ).modifiedEntity
    }

    companion object {
        const val MIN_RATING = 1
        const val MAX_RATING = 5
        const val DEFAULT_RATING = 3
    }
}
