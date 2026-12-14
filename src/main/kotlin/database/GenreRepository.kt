package com.github.korurg.database

import com.github.korurg.database.domain.GenreRow
import com.github.korurg.database.entity.TmdbGenre
import com.github.korurg.database.entity.genreId
import com.github.korurg.database.entity.language
import com.github.korurg.database.entity.media
import com.github.korurg.database.entity.name
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.asc
import org.babyfish.jimmer.sql.kt.ast.expression.eq

/**
 * TMDB's genre catalog: the full list per language, replaced wholesale.
 *
 * Genres belong to the whole catalog rather than to one title, which is why they are
 * read and written apart from [TitleRepository].
 */
class GenreRepository(private val sql: KSqlClient) {

    /** Replaces the stored genres of one language with [genres] as returned by TMDB. */
    fun replaceGenres(language: Language, genres: List<GenreRow>) {
        // Delete and insert are one catalog update: a failure between them would leave
        // the language with no genres at all.
        sql.transaction {
            sql.createDelete(TmdbGenre::class) {
                where(table.language eq language)
            }.execute()
            sql.saveEntities(
                genres.map { row ->
                    TmdbGenre {
                        this.language = language
                        media = row.media
                        genreId = row.genreId
                        name = row.name
                    }
                },
            )
        }
    }

    /** Genres of one language keyed by TMDB genre id, for naming a title's genres. */
    fun genres(language: Language): Map<Int, String> = sql.createQuery(TmdbGenre::class) {
        where(table.language eq language)
        select(table)
    }.execute().associate { it.genreId to it.name }

    fun genresByMedia(language: Language, media: MediaType): List<TmdbGenre> = sql.createQuery(TmdbGenre::class) {
        where(table.language eq language)
        where(table.media eq media)
        orderBy(table.genreId.asc())
        select(table)
    }.execute()

    /** How many genres are stored for [language]; used to tell "loaded" from "not". */
    fun genreCount(language: Language): Int = sql.createQuery(TmdbGenre::class) {
        where(table.language eq language)
        selectCount()
    }.fetchOne().toInt()
}
