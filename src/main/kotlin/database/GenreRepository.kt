package com.github.korurg.database

import com.github.korurg.database.domain.tmdb.GenreRow
import com.github.korurg.database.entity.tmdb.TmdbGenre
import com.github.korurg.database.entity.tmdb.TmdbGenreTranslation
import com.github.korurg.database.entity.tmdb.genre
import com.github.korurg.database.entity.tmdb.genreId
import com.github.korurg.database.entity.tmdb.id
import com.github.korurg.database.entity.tmdb.language
import com.github.korurg.database.entity.tmdb.media
import com.github.korurg.database.entity.tmdb.name
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.asc
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * TMDB's genre catalog: one genre row per media type and localized names per language.
 *
 * A language refresh replaces only its names, so genre rows referenced by
 * [com.github.korurg.database.entity.tmdb.TmdbTitleGenre] stay in place.
 */
class GenreRepository(private val sql: KSqlClient) {

    /** Replaces the stored genre names of one language with [genres] as returned by TMDB. */
    fun replaceGenres(language: Language, genres: List<GenreRow>) {
        val rows = genres.distinctBy { it.media to it.genreId }
        // Delete and insert are one catalog update: a failure between them would leave
        // the language with no genres at all.
        sql.transaction {
            sql.createDelete(TmdbGenreTranslation::class) {
                where(table.language eq language)
            }.execute()
            val existing = sql.createQuery(TmdbGenre::class) {
                select(table)
            }.execute().associateBy { it.media to it.genreId }
            rows.forEach { row ->
                val current = existing[row.media to row.genreId]
                val genre = sql.saveOrInsert(
                    current,
                    TmdbGenre {
                        current?.let { id = it.id }
                        media = row.media
                        genreId = row.genreId
                    },
                )
                sql.save(
                    TmdbGenreTranslation {
                        genre { id = genre.id }
                        this.language = language
                        name = row.name
                    },
                )
            }
        }
    }

    /** Stores the names of [rows] in [language] without touching other genres. */
    fun saveGenreNames(language: Language, rows: List<GenreRow>) {
        if (rows.isEmpty()) return
        sql.transaction { saveGenreNamesInTransaction(language, rows) }
    }

    internal fun saveGenreNamesInTransaction(language: Language, rows: List<GenreRow>) {
        val distinct = rows.distinctBy { it.media to it.genreId }
        if (distinct.isEmpty()) return
        distinct.forEach { row ->
            val genre = genreEntity(row.media, row.genreId) ?: sql.saveOrInsert(
                null,
                TmdbGenre {
                    media = row.media
                    genreId = row.genreId
                },
            )
            val existing = sql.createQuery(TmdbGenreTranslation::class) {
                where(table.genre.id eq genre.id)
                where(table.language eq language)
                select(table)
            }.fetchOneOrNull()
            sql.saveOrInsert(
                existing,
                TmdbGenreTranslation {
                    existing?.let { id = it.id }
                    genre { id = genre.id }
                    this.language = language
                    name = row.name
                },
            )
        }
    }

    /** Genres of one language keyed by TMDB genre id, for naming a title's genres. */
    fun genres(language: Language): Map<Int, String> {
        val translations = sql.createQuery(TmdbGenreTranslation::class) {
            where(table.language eq language)
            select(table)
        }.execute()
        if (translations.isEmpty()) return emptyMap()
        val genres = sql.createQuery(TmdbGenre::class) {
            where(table.id valueIn translations.map { it.genre.id }.distinct())
            select(table)
        }.execute().associateBy { it.id }
        return translations.mapNotNull { translation ->
            genres[translation.genre.id]?.let { genre -> genre.genreId to translation.name }
        }.toMap()
    }

    fun genresByMedia(language: Language, media: MediaType): List<GenreRow> {
        val genres = sql.createQuery(TmdbGenre::class) {
            where(table.media eq media)
            orderBy(table.genreId.asc())
            select(table)
        }.execute()
        if (genres.isEmpty()) return emptyList()
        val translations = sql.createQuery(TmdbGenreTranslation::class) {
            where(table.language eq language)
            where(table.genre.id valueIn genres.map { it.id })
            select(table)
        }.execute().associateBy { it.genre.id }
        return genres.mapNotNull { genre ->
            translations[genre.id]?.let { GenreRow(genreId = genre.genreId, name = it.name, media = genre.media) }
        }
    }

    /** How many genres are stored for [language]; used to tell "loaded" from "not". */
    fun genreCount(language: Language): Int = sql.createQuery(TmdbGenreTranslation::class) {
        where(table.language eq language)
        selectCount()
    }.fetchOne().toInt()

    private fun genreEntity(media: MediaType, genreId: Int): TmdbGenre? = sql.createQuery(TmdbGenre::class) {
        where(table.media eq media)
        where(table.genreId eq genreId)
        select(table)
    }.fetchOneOrNull()
}
