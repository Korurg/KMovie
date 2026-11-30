package com.github.korurg.database

import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.database.entity.TmdbGenre
import com.github.korurg.database.entity.TmdbReleaseLink
import com.github.korurg.database.entity.TmdbTitle
import com.github.korurg.database.entity.TitleTranslation
import com.github.korurg.database.entity.TmdbTitleTranslation
import com.github.korurg.database.domain.GenreRow
import com.github.korurg.database.entity.createdAt
import com.github.korurg.database.entity.genreId
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.jackettReleaseId
import com.github.korurg.database.entity.language
import com.github.korurg.database.entity.media
import com.github.korurg.database.entity.mediaType
import com.github.korurg.database.entity.originalTitle
import com.github.korurg.database.entity.title
import com.github.korurg.database.entity.tmdbId
import com.github.korurg.database.entity.translations
import com.github.korurg.database.entity.tmdbTitle
import com.github.korurg.database.entity.jackettRelease
import com.github.korurg.database.entity.updatedAt
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.asc
import org.babyfish.jimmer.sql.kt.ast.expression.desc
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * TMDB titles the user watched, their translations, the genre catalog and the
 * releases found for titles.
 *
 * Titles are deduplicated by `media_type` + `tmdb_id` so opening the same film twice
 * updates one row instead of creating another. Name and description are stored per
 * language in [TmdbTitleTranslation]: a language switch reuses what is already there
 * and only the missing language is fetched. The genre table is refreshed wholesale
 * per language, because TMDB issues the full list in one call.
 */
class TmdbRepository(private val sql: KSqlClient) {

    /** Returns the stored title, creating or updating it by media type and TMDB id. */
    fun saveTitle(
        mediaType: MediaType,
        tmdbId: Long,
        translation: TitleTranslation,
        posterPath: String?,
        backdropPath: String?,
        releaseYear: Int?,
        voteAverage: Double?,
    ): TmdbTitle {
        val now = System.currentTimeMillis()
        val existing = byTmdbId(mediaType, tmdbId)
        val draft = TmdbTitle {
            this.mediaType = mediaType
            this.tmdbId = tmdbId
            this.posterPath = posterPath
            this.backdropPath = backdropPath
            this.releaseYear = releaseYear
            this.voteAverage = voteAverage
            createdAt = existing?.createdAt ?: now
            updatedAt = now
        }
        val saved = sql.save(draft).modifiedEntity
        saveTranslation(saved.id, translation, now)
        return saved
    }

    /**
     * Adds or updates one language of a title. A translation is content-keyed by
     * (title, language), so the same title saved twice keeps a single row per
     * language and the English one written on Watch is not lost when Russian arrives.
     */
    fun saveTranslation(
        tmdbTitleId: Long,
        translation: TitleTranslation,
        now: Long = System.currentTimeMillis()
    ): TmdbTitleTranslation {
        val existing = translation(tmdbTitleId, translation.language)
        val draft = TmdbTitleTranslation {
            tmdbTitle { id = tmdbTitleId }
            language = translation.language
            title = translation.title
            originalTitle = translation.originalTitle
            overview = translation.overview
            updatedAt = existing?.updatedAt ?: now
        }
        return sql.save(draft).modifiedEntity
    }

    fun translation(tmdbTitleId: Long, language: Language): TmdbTitleTranslation? =
        sql.createQuery(TmdbTitleTranslation::class) {
            where(table.tmdbTitle.id eq tmdbTitleId)
            where(table.language eq language)
            select(table)
        }.fetchOneOrNull()

    /** Every language stored for the given titles, keyed by title id and language. */
    fun translations(tmdbTitleIds: Collection<Long>): Map<Long, Map<Language, TmdbTitleTranslation>> {
        if (tmdbTitleIds.isEmpty()) return emptyMap()
        return sql.createQuery(TmdbTitleTranslation::class) {
            where(table.tmdbTitle.id valueIn tmdbTitleIds)
            select(table)
        }.execute().groupBy { it.tmdbTitle.id }
            .mapValues { (_, rows) -> rows.associateBy { it.language } }
    }

    /** Every language stored for a title, keyed by language. */
    fun translations(tmdbTitleId: Long): Map<Language, TmdbTitleTranslation> =
        sql.createQuery(TmdbTitleTranslation::class) {
            where(table.tmdbTitle.id eq tmdbTitleId)
            select(table)
        }.execute().associateBy { it.language }

    fun byTmdbId(mediaType: MediaType, tmdbId: Long): TmdbTitle? = sql.createQuery(TmdbTitle::class) {
        where(table.mediaType eq mediaType)
        where(table.tmdbId eq tmdbId)
        select(table)
    }.fetchOneOrNull()

    fun titleById(id: Long): TmdbTitle? = sql.createQuery(TmdbTitle::class) {
        where(table.id eq id)
        select(table)
    }.fetchOneOrNull()

    /** Titles the user watched, most recently picked first. */
    fun recentTitles(limit: Int = 50): List<TmdbTitle> = sql.createQuery(TmdbTitle::class) {
        orderBy(table.updatedAt.desc())
        select(table)
    }.limit(limit).execute()

    /** Replaces the stored genres of one language with [genres] as returned by TMDB. */
    fun replaceGenres(language: Language, genres: List<GenreRow>) {
        sql.createDelete(TmdbGenre::class) {
            where(table.language eq language)
        }.execute()
        if (genres.isEmpty()) return
        sql.saveEntities(
            genres.map { row ->
                TmdbGenre {
                    this.language = language
                    media = row.media
                    genreId = row.genreId
                    name = row.name
                }
            }
        )
    }

    /** Genres of one language keyed by TMDB genre id, for naming a title's genres. */
    fun genres(language: Language): Map<Int, String> = sql.createQuery(TmdbGenre::class) {
        where(table.language eq language)
        select(table)
    }.execute().associate { it.genreId to it.name }

    fun genresByMedia(language: Language, media: MediaType): List<TmdbGenre> =
        sql.createQuery(TmdbGenre::class) {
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

    /** Links a release to a title; calling it twice keeps one link. */
    fun linkRelease(tmdbTitle: TmdbTitle, release: JackettRelease) {
        val exists = sql.createQuery(TmdbReleaseLink::class) {
            where(table.tmdbTitle.id eq tmdbTitle.id)
            where(table.jackettRelease.id eq release.id)
            select(table)
        }.fetchOneOrNull() != null
        if (exists) return
        sql.save(
            TmdbReleaseLink {
                tmdbTitle { id = tmdbTitle.id }
                jackettRelease { id = release.id }
                createdAt = System.currentTimeMillis()
            }
        )
    }

    /**
     * Releases already linked to a title, newest first. Lets the item view offer
     * earlier finds without another Jackett round trip.
     */
    fun linkedReleases(tmdbTitle: TmdbTitle): List<JackettRelease> {
        val links = sql.createQuery(TmdbReleaseLink::class) {
            where(table.tmdbTitle.id eq tmdbTitle.id)
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyList()
        val releases = sql.createQuery(JackettRelease::class) {
            where(table.id valueIn links.map { it.jackettRelease.id })
            select(table)
        }.execute().associateBy { it.id }
        return links.sortedByDescending { it.createdAt }
            .mapNotNull { link -> releases[link.jackettRelease.id] }
    }

    /**
     * The title a release was found for, if any: used by the home screen posters.
     *
     * Returns the whole link row rather than re-reading the title by id, because the
     * draft [TmdbReleaseLink.tmdbTitle] is an id-only association: resolving it here
     * would give a title without its paths.
     */
    fun linkByReleaseId(jackettReleaseId: Long): TmdbReleaseLink? = sql.createQuery(TmdbReleaseLink::class) {
        where(table.jackettRelease.id eq jackettReleaseId)
        select(table)
    }.fetchOneOrNull()

    /**
     * Titles linked to the given [jackettReleaseIds], keyed by that id.
     *
     * Link rows come back with an id-only title (Jimmer loads associations shallowly
     * unless asked), so the titles are read once, in full, by those ids.
     */
    fun titlesByReleaseIds(jackettReleaseIds: Collection<Long>): Map<Long, TmdbTitle> {
        if (jackettReleaseIds.isEmpty()) return emptyMap()
        val links = sql.createQuery(TmdbReleaseLink::class) {
            where(table.jackettRelease.id valueIn jackettReleaseIds)
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyMap()
        val titleIds = links.map { it.tmdbTitle.id }.distinct()
        val titles = sql.createQuery(TmdbTitle::class) {
            where(table.id valueIn titleIds)
            select(table)
        }.execute().associateBy { it.id }
        return links.mapNotNull { link ->
            titles[link.tmdbTitle.id]?.let { link.jackettRelease.id to it }
        }.toMap()
    }
}
