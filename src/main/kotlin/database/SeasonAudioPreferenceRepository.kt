package com.github.korurg.database

import com.github.korurg.database.domain.application.SeasonAudioPreferenceRecord
import com.github.korurg.database.entity.application.SeasonAudioPreference
import com.github.korurg.database.entity.application.id
import com.github.korurg.database.entity.application.seasonNumber
import com.github.korurg.database.entity.application.title
import com.github.korurg.database.mapper.toRecord
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq

/**
 * The preferred studio of each season of a series.
 *
 * Written when the user asks to remember a picker choice for the season and read
 * before a file of that season starts. A title-wide preference is the fallback when
 * the season has none.
 */
class SeasonAudioPreferenceRepository(private val sql: KSqlClient) {

    /** The studio preferred for [titleId] season [seasonNumber], if any. */
    fun find(titleId: Long, seasonNumber: Int): SeasonAudioPreferenceRecord? =
        sql.createQuery(SeasonAudioPreference::class) {
            where(table.title.id eq titleId)
            where(table.seasonNumber eq seasonNumber)
            select(table)
        }.fetchOneOrNull()?.toRecord()

    /** Stores the preference, replacing the previous one for that season. */
    fun remember(titleId: Long, seasonNumber: Int, studioId: Long): SeasonAudioPreferenceRecord {
        val existing = sql.createQuery(SeasonAudioPreference::class) {
            where(table.title.id eq titleId)
            where(table.seasonNumber eq seasonNumber)
            select(table)
        }.fetchOneOrNull()
        val draft = SeasonAudioPreference {
            existing?.let { id = it.id }
            title { id = titleId }
            this.seasonNumber = seasonNumber
            studio { id = studioId }
            updatedAt = System.currentTimeMillis()
        }
        return sql.saveOrInsert(existing, draft).toRecord()
    }
}
