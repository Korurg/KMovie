package com.github.korurg.database

import com.github.korurg.database.domain.TitleTextRecord
import com.github.korurg.database.domain.TitleTranslation
import com.github.korurg.database.entity.Title
import com.github.korurg.database.entity.TitleText
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.language
import com.github.korurg.database.entity.nameKey
import com.github.korurg.database.entity.titleRow
import com.github.korurg.database.entity.updatedAt
import com.github.korurg.shared.language.Language
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * Adds or updates one language of a title. A translation is content-keyed by
 * (title, language), so the same title saved twice keeps a single row per
 * language and the English one written on Watch is not lost when Russian arrives.
 */
fun TitleRepository.saveTranslation(
    titleId: Long,
    translation: TitleTranslation,
    now: Long = System.currentTimeMillis(),
): TitleTextRecord {
    val existing = translationEntity(titleId, translation.language)
    val draft = TitleText {
        existing?.let { id = it.id }
        titleRow { id = titleId }
        language = translation.language
        name = translation.title
        originalTitle = translation.originalTitle
        overview = translation.overview
        updatedAt = existing?.updatedAt ?: now
    }
    val saved = sql.saveOrInsert(existing, draft)
    // A title's merge key follows its name: a Jackett-born title gains its TMDB
    // name here and stays findable by it. A partial update, not `save`: an entity
    // draft would blank the columns it does not carry.
    sql.createUpdate(Title::class) {
        where(table.id eq titleId)
        set(table.nameKey, TitleRepository.nameKey(translation.title))
        set(table.updatedAt, now)
    }.execute()
    return saved.toRecord()
}

/** The entity behind a translation; used by the writer, not exposed. */
private fun TitleRepository.translationEntity(titleId: Long, language: Language): TitleText? =
    sql.createQuery(TitleText::class) {
        where(table.titleRow.id eq titleId)
        where(table.language eq language)
        select(table)
    }.fetchOneOrNull()

fun TitleRepository.translation(titleId: Long, language: Language): TitleTextRecord? =
    sql.createQuery(TitleText::class) {
        where(table.titleRow.id eq titleId)
        where(table.language eq language)
        select(table)
    }.fetchOneOrNull()?.toRecord()

/** Every language stored for the given titles, keyed by title id and language. */
fun TitleRepository.translations(titleIds: Collection<Long>): Map<Long, Map<Language, TitleTextRecord>> {
    if (titleIds.isEmpty()) return emptyMap()
    return sql.createQuery(TitleText::class) {
        where(table.titleRow.id valueIn titleIds)
        select(table)
    }.execute().groupBy { it.titleRow.id }
        .mapValues { (_, rows) -> rows.associateBy({ it.language }, { it.toRecord() }) }
}

/** Every language stored for a title, keyed by language. */
fun TitleRepository.translations(titleId: Long): Map<Language, TitleTextRecord> = sql.createQuery(TitleText::class) {
    where(table.titleRow.id eq titleId)
    select(table)
}.execute().associateBy({ it.language }, { it.toRecord() })
