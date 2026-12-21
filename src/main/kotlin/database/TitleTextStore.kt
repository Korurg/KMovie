package com.github.korurg.database

import com.github.korurg.database.domain.TitleTextRecord
import com.github.korurg.database.domain.TitleTranslation
import com.github.korurg.database.entity.Title
import com.github.korurg.database.entity.TmdbTitleTranslation
import com.github.korurg.database.entity.fallbackName
import com.github.korurg.database.entity.fetchBy
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.nameKey
import com.github.korurg.database.entity.tmdbTitle
import com.github.korurg.database.entity.updatedAt
import com.github.korurg.shared.language.Language
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn
import com.github.korurg.database.domain.TmdbTitleTranslation as TmdbTitleTranslationInput

/** Title translations: TMDB text per language with a release-name fallback. */
internal class TitleTextStore(private val sql: KSqlClient) {
    private val titles = TitleCoreStore(sql)
    private val tmdbTitles = TmdbTitleStore(sql)

    fun saveTranslation(
        titleId: Long,
        translation: TitleTranslation,
        now: Long = System.currentTimeMillis(),
    ): TitleTextRecord {
        val title = checkNotNull(titles.titleEntity(titleId)) { "title $titleId not found" }
        val tmdbTitleId = title.tmdbTitle?.id
        if (tmdbTitleId != null) {
            val saved = tmdbTitles.saveTranslation(
                tmdbTitleId,
                TmdbTitleTranslationInput(
                    language = translation.language,
                    title = translation.title,
                    originalTitle = translation.originalTitle,
                    overview = translation.overview,
                ),
                now,
            )
            updateTitleName(titleId, translation.title, now)
            return saved.toTitleTextRecord()
        }
        updateFallbackName(titleId, translation.title, now)
        return TitleTextRecord(
            language = translation.language,
            name = translation.title,
            originalTitle = translation.originalTitle,
            overview = translation.overview,
        )
    }

    fun translation(titleId: Long, language: Language): TitleTextRecord? {
        val title = titles.titleEntity(titleId) ?: return null
        val tmdbTitleId = title.tmdbTitle?.id
        val translation = tmdbTitleId?.let { id ->
            tmdbTitles.translation(id, language)
                ?: if (language != Language.FALLBACK) tmdbTitles.translation(id, Language.FALLBACK) else null
        }
        val fallbackName = title.fallbackName
        return when {
            translation != null -> translation.toTitleTextRecord()
            fallbackName != null -> TitleTextRecord(language, fallbackName, null, null)
            else -> null
        }
    }

    fun translations(titleIds: Collection<Long>): Map<Long, Map<Language, TitleTextRecord>> {
        if (titleIds.isEmpty()) return emptyMap()
        val rows = sql.createQuery(Title::class) {
            where(table.id valueIn titleIds)
            select(
                table.fetchBy {
                    allScalarFields()
                    tmdbTitle { allScalarFields() }
                },
            )
        }.execute()
        if (rows.isEmpty()) return emptyMap()
        val tmdbTitleIds = rows.mapNotNull { it.tmdbTitle?.id }.distinct()
        val tmdbTranslations = if (tmdbTitleIds.isEmpty()) {
            emptyMap()
        } else {
            sql.createQuery(TmdbTitleTranslation::class) {
                where(table.tmdbTitle.id valueIn tmdbTitleIds)
                select(table)
            }.execute().groupBy({ it.tmdbTitle.id }, { it.toTitleTextRecord() })
                .mapValues { (_, translations) -> translations.associateBy { it.language } }
        }
        val result = linkedMapOf<Long, Map<Language, TitleTextRecord>>()
        rows.forEach { title ->
            val byLanguage = linkedMapOf<Language, TitleTextRecord>()
            title.tmdbTitle?.id?.let { tmdbTranslations[it] }?.let { byLanguage.putAll(it) }
            val fallbackName = title.fallbackName
            if (fallbackName != null && byLanguage[Language.FALLBACK] == null) {
                byLanguage[Language.FALLBACK] = TitleTextRecord(
                    language = Language.FALLBACK,
                    name = fallbackName,
                    originalTitle = null,
                    overview = null,
                )
            }
            if (byLanguage.isNotEmpty()) result[title.id] = byLanguage
        }
        return result
    }

    fun translations(titleId: Long): Map<Language, TitleTextRecord> {
        val title = titles.titleEntity(titleId) ?: return emptyMap()
        val result = linkedMapOf<Language, TitleTextRecord>()
        val tmdbTitleId = title.tmdbTitle?.id
        if (tmdbTitleId != null) {
            tmdbTitles.translations(tmdbTitleId).forEach { result[it.language] = it.toTitleTextRecord() }
        }
        val fallbackName = title.fallbackName
        if (fallbackName != null && result[Language.FALLBACK] == null) {
            result[Language.FALLBACK] = TitleTextRecord(
                language = Language.FALLBACK,
                name = fallbackName,
                originalTitle = null,
                overview = null,
            )
        }
        return result
    }

    private fun updateTitleName(titleId: Long, name: String, now: Long) {
        sql.createUpdate(Title::class) {
            where(table.id eq titleId)
            set(table.nameKey, TitleKeys.nameKey(name))
            set(table.updatedAt, now)
        }.execute()
    }

    private fun updateFallbackName(titleId: Long, name: String, now: Long) {
        sql.createUpdate(Title::class) {
            where(table.id eq titleId)
            set(table.fallbackName, name)
            set(table.nameKey, TitleKeys.nameKey(name))
            set(table.updatedAt, now)
        }.execute()
    }
}
