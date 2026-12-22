package com.github.korurg.database

import com.github.korurg.database.domain.tmdb.GenreRow
import com.github.korurg.database.domain.tmdb.TmdbEpisodeRecord
import com.github.korurg.database.domain.tmdb.TmdbEpisodeSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbSeasonRecord
import com.github.korurg.database.domain.tmdb.TmdbSeasonSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleGenreRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleRelations
import com.github.korurg.database.domain.tmdb.TmdbTitleSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslationRecord
import com.github.korurg.database.mapper.toRecord
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient

/** TMDB title, its localized text and genre links. */
class TmdbTitleRepository(private val sql: KSqlClient) {
    private val credits = TmdbTitleCreditsRepository(sql)
    private val references = TmdbTitleReferencesRepository(sql)
    private val seasonStore = TmdbTitleSeasonRepository(sql)
    private val episodeStore = TmdbTitleEpisodeRepository(sql)
    private val genreStore = GenreRepository(sql)
    internal val store = TmdbTitleCoreRepository(sql)

    /**
     * Creates or updates the title by `(media_type, tmdb_id)`, saves one language of
     * its text and, when [TmdbTitleSaveRequest.genreIds] is not `null`, replaces its
     * genre links.
     */
    fun saveTitle(request: TmdbTitleSaveRequest, now: Long = System.currentTimeMillis()): TmdbTitleRecord =
        sql.transaction { store.saveTitle(request, now) }

    /** The title known by its media type and TMDB id, or `null`. */
    fun findTitle(mediaType: MediaType, tmdbId: Long): TmdbTitleRecord? =
        store.titleEntity(mediaType, tmdbId)?.toRecord()

    /** One language's text, falling back to [Language.FALLBACK] when the language is missing. */
    fun translation(titleId: Long, language: Language): TmdbTitleTranslationRecord? =
        store.translation(titleId, language)?.toRecord()

    /** Genre links of the title, ordered by TMDB genre id, with localized names when known. */
    fun genres(titleId: Long, language: Language): List<TmdbTitleGenreRecord> = store.genres(titleId, language)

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

    /** Replaces the title's seasons with [seasons] and removes seasons no longer present. */
    fun saveSeasons(titleId: Long, seasons: List<TmdbSeasonSaveRequest>, now: Long = System.currentTimeMillis()) {
        sql.transaction { seasonStore.saveSeasons(titleId, seasons, now) }
    }

    /** Seasons of the title ordered by season number, with text in [language] or fallback. */
    fun seasons(titleId: Long, language: Language): List<TmdbSeasonRecord> = seasonStore.seasons(titleId, language)

    /** Replaces one season's episodes with [episodes] and removes episodes no longer present. */
    fun saveEpisodes(
        titleId: Long,
        seasonNumber: Int,
        episodes: List<TmdbEpisodeSaveRequest>,
        now: Long = System.currentTimeMillis(),
    ) {
        sql.transaction { episodeStore.saveEpisodes(titleId, seasonNumber, episodes, now) }
    }

    /** Episodes of one season ordered by episode number, with text in [language] or fallback. */
    fun episodes(titleId: Long, seasonNumber: Int, language: Language): List<TmdbEpisodeRecord> =
        episodeStore.episodes(titleId, seasonNumber, language)

    /**
     * Saves the whole TMDB title graph in one transaction: title and translation, genres,
     * credits, references and seasons. A failure leaves no partially written graph.
     */
    fun saveGraph(
        request: TmdbTitleSaveRequest,
        relations: TmdbTitleRelations,
        seasons: List<TmdbSeasonSaveRequest>,
        genres: List<GenreRow>,
        now: Long = System.currentTimeMillis(),
    ): TmdbTitleRecord = sql.transaction {
        val saved = store.saveTitle(request, now)
        genreStore.saveGenreNamesInTransaction(request.translation.language, genres)
        credits.saveCredits(saved.id, relations.cast, relations.crew, now)
        references.saveReferences(
            saved.id,
            relations.countries,
            relations.companies,
            relations.spokenLanguages,
            now,
        )
        seasonStore.saveSeasons(saved.id, seasons, now)
        saved
    }
}

/** Every stored language of a TMDB title's text, keyed by language. */
fun TmdbTitleRepository.translations(titleId: Long): Map<Language, TmdbTitleTranslationRecord> =
    store.translations(titleId).associateBy({ it.language }, { it.toRecord() })
