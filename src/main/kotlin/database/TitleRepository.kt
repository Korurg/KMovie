package com.github.korurg.database

import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleSaveRequest
import com.github.korurg.database.entity.application.Episode
import com.github.korurg.database.entity.application.Title
import com.github.korurg.database.entity.application.TitleOrigin
import com.github.korurg.database.entity.application.id
import com.github.korurg.database.entity.application.updatedAt
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.desc
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * The title library: titles themselves and how they are called.
 *
 * A title is deduplicated by its linked TMDB title when it has one and by the
 * normalized name plus year otherwise, so a Jackett-born title that later meets TMDB
 * keeps its row, its releases and its watch history. TMDB metadata and translations
 * live in the TMDB tables; the application title keeps only its own fields and a
 * release-name fallback.
 */
class TitleRepository(private val client: KSqlClient) {
    private val core = TitleCoreRepository(client)
    private val tmdbWriter = TitleTmdbWriter(client)

    /**
     * Returns the title known to TMDB, creating it or updating it by media type and
     * TMDB id, and linking it to the TMDB title row.
     */
    fun saveTitle(request: TitleSaveRequest): TitleRecord {
        val saved = client.transaction {
            val now = System.currentTimeMillis()
            val tmdbTitleId = tmdbWriter.saveTitle(request, now)
            val existing = core.titleEntityByTmdb(tmdbTitleId)
            val draft = Title {
                existing?.let { id = it.id }
                mediaType = request.mediaType
                origin = TitleOrigin.TMDB
                nameKey = TitleKeys.nameKey(request.translation.title)
                releaseYear = request.releaseYear ?: existing?.releaseYear
                fallbackName = existing?.fallbackName
                tmdbTitle { id = tmdbTitleId }
                createdAt = existing?.createdAt ?: now
                updatedAt = now
            }
            client.saveOrInsert(existing, draft)
        }
        return core.record(saved)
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
    fun saveReleaseTitle(mediaType: MediaType, name: String, year: Int?): TitleRecord {
        val now = System.currentTimeMillis()
        val existing = core.titleEntityByNameKey(mediaType, name, year)
        val existingTmdb = existing?.tmdbTitle
        val draft = Title {
            existing?.let { id = it.id }
            this.mediaType = mediaType
            origin = existing?.origin ?: TitleOrigin.RELEASE
            this.nameKey = TitleKeys.nameKey(name)
            this.releaseYear = existing?.releaseYear ?: year
            fallbackName = existing?.fallbackName ?: if (existingTmdb == null) name else null
            existingTmdb?.let { tmdbTitle { id = it.id } }
            createdAt = existing?.createdAt ?: now
            updatedAt = now
        }
        val saved = client.saveOrInsert(existing, draft)
        return core.record(saved)
    }

    /**
     * Points a release-born title at its TMDB id once the two are matched.
     *
     * The title keeps its row and everything attached to it; only the origin changes,
     * because from now on TMDB is what fills the card.
     */
    fun attachTmdbId(title: TitleRecord, tmdbId: Long): TitleRecord =
        client.transaction { core.attachTmdbIdInTransaction(title, tmdbId) }

    /**
     * The title known to [source] by [externalId], or `null` when nothing is stored.
     *
     * [mediaType] is part of the key: TMDB numbers films and series together, so the
     * same id twice is two titles. TMDB is the only external source stored today.
     */
    fun byExternalId(source: String, mediaType: MediaType, externalId: String): TitleRecord? {
        if (source != TitleKeys.EXTERNAL_SOURCE_TMDB) return null
        val tmdbId = externalId.toLongOrNull() ?: return null
        return core.titleEntityByTmdb(mediaType, tmdbId)?.let(core::record)
    }

    /** TMDB id of a stored title, or `null` for a release-born one nobody matched yet. */
    fun tmdbId(titleId: Long): Long? = core.linkedTmdbId(titleId)

    /** A stored title by its normalized name and year: the release-born side of a merge. */
    fun byNameKey(mediaType: MediaType, name: String, year: Int?): TitleRecord? =
        core.titleEntityByNameKey(mediaType, name, year)?.let(core::record)

    /** A stored title by its row id. */
    fun titleById(id: Long): TitleRecord? = core.titleEntity(id)?.let(core::record)

    /** Titles the user watched, most recently picked first. */
    fun recentTitles(limit: Int = 50): List<TitleRecord> = core.records(
        client.createQuery(Title::class) {
            orderBy(table.updatedAt.desc())
            select(table)
        }.limit(limit).execute(),
    )

    /** Stored titles by their row ids, keyed by id. */
    fun titlesByIds(ids: Collection<Long>): Map<Long, TitleRecord> = core.recordsByIds(ids)

    /** Owning title id for every existing episode row, keyed by episode id. */
    fun titleIdsOfEpisodes(episodeIds: Collection<Long>): Map<Long, Long> {
        if (episodeIds.isEmpty()) return emptyMap()
        return client.createQuery(Episode::class) {
            where(table.id valueIn episodeIds.distinct())
            select(table)
        }.execute().associate { it.id to it.title.id }
    }
}
