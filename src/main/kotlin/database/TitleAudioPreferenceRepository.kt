package com.github.korurg.database

import com.github.korurg.database.entity.TitleAudioPreference
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.studio
import com.github.korurg.database.entity.title
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq

/**
 * The preferred studio of each title.
 *
 * Written on every remembered choice for a title (picker, single-track auto and
 * playback) and read before a new torrent of the same title starts, so the choice
 * follows the title, not the torrent.
 */
class TitleAudioPreferenceRepository(private val sql: KSqlClient) {

    /** The studio preferred for [titleId], if any choice was ever remembered. */
    fun find(titleId: Long): TitleAudioPreference? = sql.createQuery(TitleAudioPreference::class) {
        where(table.title.id eq titleId)
        select(table)
    }.fetchOneOrNull()

    /** Stores the preference, replacing the previous one. */
    fun remember(titleId: Long, studioId: Long): TitleAudioPreference {
        val existing = find(titleId)
        val draft = TitleAudioPreference {
            existing?.let { id = it.id }
            title { id = titleId }
            studio { id = studioId }
            updatedAt = System.currentTimeMillis()
        }
        return sql.saveOrInsert(existing, draft)
    }
}
