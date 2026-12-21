package com.github.korurg.database

import com.github.korurg.database.domain.TmdbTitleGenreRecord
import com.github.korurg.database.domain.TmdbTitleRecord
import com.github.korurg.database.domain.TmdbTitleRelations
import com.github.korurg.database.domain.TmdbTitleSaveRequest
import com.github.korurg.database.domain.TmdbTitleTranslation
import com.github.korurg.database.domain.TmdbTitleTranslationRecord
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient

/** TMDB title, its localized text and genre links. */
class TmdbTitleRepository(private val sql: KSqlClient) {
    private val store = TmdbTitleStore(sql)
    private val credits = TmdbTitleCreditsStore(sql)
    private val references = TmdbTitleReferencesStore(sql)

    /**
     * Creates or updates the title by `(media_type, tmdb_id)`, saves one language of
     * its text and, when [TmdbTitleSaveRequest.genreIds] is not `null`, replaces its
     * genre links.
     */
    fun saveTitle(request: TmdbTitleSaveRequest, now: Long = System.currentTimeMillis()): TmdbTitleRecord =
        sql.transaction { store.saveTitle(request, now) }

    /** Saves one language of a title's text without touching the title row. */
    fun saveTranslation(
        titleId: Long,
        translation: TmdbTitleTranslation,
        now: Long = System.currentTimeMillis(),
    ): TmdbTitleTranslationRecord = sql.transaction { store.saveTranslation(titleId, translation, now) }

    /** The title known by its media type and TMDB id, or `null`. */
    fun findTitle(mediaType: MediaType, tmdbId: Long): TmdbTitleRecord? =
        store.titleEntity(mediaType, tmdbId)?.toRecord()

    /** The title with the given row id, or `null`. */
    fun findTitleById(id: Long): TmdbTitleRecord? = store.titleEntityById(id)?.toRecord()

    /** One language's text, falling back to [Language.FALLBACK] when the language is missing. */
    fun translation(titleId: Long, language: Language): TmdbTitleTranslationRecord? =
        store.translation(titleId, language)?.toRecord()
            ?: store.translation(titleId, Language.FALLBACK)?.toRecord()

    /** Every stored language of the title's text. */
    fun translations(titleId: Long): Map<Language, TmdbTitleTranslationRecord> =
        store.translations(titleId).associateBy({ it.language }, { it.toRecord() })

    /** Genre links of the title, ordered by TMDB genre id, with localized names when known. */
    fun genres(titleId: Long, language: Language): List<TmdbTitleGenreRecord> = store.genres(titleId, language)

    /** Replaces genre links of the title by TMDB genre ids. */
    fun replaceGenres(titleId: Long, mediaType: MediaType, genreIds: Collection<Int>) {
        sql.transaction { store.replaceGenres(titleId, mediaType, genreIds) }
    }

    /** Replaces cast, crew, countries, companies and spoken languages of the title. */
    fun saveRelations(titleId: Long, relations: TmdbTitleRelations, now: Long = System.currentTimeMillis()) {
        sql.transaction {
            credits.saveCredits(titleId, relations.cast, relations.crew, now)
            references.saveReferences(
                titleId,
                relations.countries,
                relations.companies,
                relations.spokenLanguages,
                now,
            )
        }
    }

    /** Reads cast, crew, countries, companies and spoken languages of the title. */
    fun relations(titleId: Long): TmdbTitleRelations = TmdbTitleRelations(
        cast = credits.cast(titleId),
        crew = credits.crew(titleId),
        countries = references.countries(titleId),
        companies = references.companies(titleId),
        spokenLanguages = references.spokenLanguages(titleId),
    )
}
