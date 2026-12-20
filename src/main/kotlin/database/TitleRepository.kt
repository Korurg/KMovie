package com.github.korurg.database

import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.domain.TitleSaveRequest
import com.github.korurg.database.domain.TitleTranslation
import com.github.korurg.database.entity.Title
import com.github.korurg.database.entity.TitleExternalId
import com.github.korurg.database.entity.TitleOrigin
import com.github.korurg.database.entity.externalId
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.mediaType
import com.github.korurg.database.entity.nameKey
import com.github.korurg.database.entity.releaseYear
import com.github.korurg.database.entity.source
import com.github.korurg.database.entity.title
import com.github.korurg.database.entity.updatedAt
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.desc
import org.babyfish.jimmer.sql.kt.ast.expression.eq

/**
 * The title library: titles themselves, where they are known and how they are called.
 *
 * A title is abstract. It is deduplicated by its TMDB id when it has one and by the
 * normalized name plus year otherwise, so a Jackett-born title that later meets TMDB
 * keeps its row, its releases and its watch history. Name and description live per
 * language in [TitleTextStore]; links and translations are exposed by
 * [TitleLinksRepository]. The genre catalog lives in [GenreRepository]: it is refreshed
 * wholesale per language, because TMDB issues the full list in one call.
 */
class TitleRepository(private val client: KSqlClient) {
    private val core = TitleCoreStore(client)
    private val texts = TitleTextStore(client)

    /**
     * Returns the title known to TMDB, creating it or updating it by media type and
     * TMDB id, and records the id itself in [TitleExternalId].
     */
    fun saveTitle(request: TitleSaveRequest): TitleRecord {
        val saved = client.transaction {
            val now = System.currentTimeMillis()
            val existing = core.titleEntityByExternalId(request.mediaType, request.tmdbId.toString())
            val draft = Title {
                existing?.let { id = it.id }
                mediaType = request.mediaType
                origin = TitleOrigin.TMDB
                nameKey = TitleKeys.nameKey(request.translation.title)
                releaseYear = request.releaseYear
                posterPath = request.posterPath
                backdropPath = request.backdropPath
                voteAverage = request.voteAverage
                createdAt = existing?.createdAt ?: now
                updatedAt = now
            }
            val saved = client.saveOrInsert(existing, draft)
            texts.saveTranslation(saved.id, request.translation, now)
            core.linkExternalId(
                saved.id,
                request.mediaType,
                TitleKeys.EXTERNAL_SOURCE_TMDB,
                request.tmdbId.toString(),
                now,
            )
            saved
        }
        return saved.toRecord()
    }

    /**
     * Returns the library title a Jackett release belongs to, creating one when the
     * release is the first thing known about it.
     *
     * This is the path that works with no TMDB key at all: the name comes from the
     * release, so the card has something to show for a film or series the catalog has
     * never heard of. [name] is what the caller already extracted from the release
     * title; [year] narrows a later match with TMDB.
     */
    fun saveReleaseTitle(mediaType: MediaType, name: String, year: Int?, language: Language): TitleRecord {
        val now = System.currentTimeMillis()
        val existing = client.createQuery(Title::class) {
            where(table.mediaType eq mediaType)
            where(table.nameKey eq TitleKeys.nameKey(name))
            year?.let { where(table.releaseYear eq it) }
            select(table)
        }.fetchOneOrNull()
        val draft = Title {
            existing?.let { id = it.id }
            this.mediaType = mediaType
            origin = existing?.origin ?: TitleOrigin.RELEASE
            this.nameKey = TitleKeys.nameKey(name)
            this.releaseYear = existing?.releaseYear ?: year
            createdAt = existing?.createdAt ?: now
            updatedAt = now
        }
        val saved = client.saveOrInsert(existing, draft)
        // A release-born name is a fallback, not an override: TMDB text already stored
        // for this title stays the one the card shows.
        if (texts.translation(saved.id, language) == null) {
            texts.saveTranslation(
                titleId = saved.id,
                translation = TitleTranslation(
                    language = language,
                    title = name,
                    originalTitle = null,
                    overview = null,
                ),
                now = now,
            )
        }
        return checkNotNull(core.titleEntity(saved.id)).toRecord()
    }

    /**
     * Points a release-born title at its TMDB id once the two are matched.
     *
     * The title keeps its row and everything attached to it; only the origin changes,
     * because from now on TMDB is what fills the card.
     */
    fun attachTmdbId(title: TitleRecord, tmdbId: Long): TitleRecord {
        // The external id and the origin change together: a failure between the two
        // used to leave a row pointing at TMDB while still marked release-born.
        return client.transaction {
            core.attachTmdbIdInTransaction(title, tmdbId)
        }
    }

    /**
     * The title known to [source] by [externalId], or `null` when nothing is stored.
     *
     * [mediaType] is part of the key: TMDB numbers films and series together, so the
     * same id twice is two titles.
     */
    fun byExternalId(source: String, mediaType: MediaType, externalId: String): TitleRecord? {
        val link = client.createQuery(TitleExternalId::class) {
            where(table.source eq source)
            where(table.mediaType eq mediaType)
            where(table.externalId eq externalId)
            select(table)
        }.fetchOneOrNull() ?: return null
        return titleById(link.title.id)
    }

    /** TMDB id of a stored title, or `null` for a release-born one nobody matched yet. */
    fun tmdbId(titleId: Long): Long? = client.createQuery(TitleExternalId::class) {
        where(table.title.id eq titleId)
        where(table.source eq TitleKeys.EXTERNAL_SOURCE_TMDB)
        select(table)
    }.fetchOneOrNull()?.externalId?.toLongOrNull()

    /** A stored title by its normalized name and year: the release-born side of a merge. */
    fun byNameKey(mediaType: MediaType, name: String, year: Int?): TitleRecord? = client.createQuery(Title::class) {
        where(table.mediaType eq mediaType)
        where(table.nameKey eq TitleKeys.nameKey(name))
        year?.let { where(table.releaseYear eq it) }
        select(table)
    }.fetchOneOrNull()?.toRecord()

    /** A stored title by its row id. */
    fun titleById(id: Long): TitleRecord? = client.createQuery(Title::class) {
        where(table.id eq id)
        select(table)
    }.fetchOneOrNull()?.toRecord()

    /** Titles the user watched, most recently picked first. */
    fun recentTitles(limit: Int = 50): List<TitleRecord> = client.createQuery(Title::class) {
        orderBy(table.updatedAt.desc())
        select(table)
    }.limit(limit).execute().map { it.toRecord() }
}
