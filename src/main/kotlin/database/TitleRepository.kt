package com.github.korurg.database

import com.github.korurg.database.domain.ReleaseRecord
import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.domain.TitleTextRecord
import com.github.korurg.database.domain.TitleTranslation
import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.database.entity.Title
import com.github.korurg.database.entity.TitleExternalId
import com.github.korurg.database.entity.TitleOrigin
import com.github.korurg.database.entity.TitleReleaseLink
import com.github.korurg.database.entity.TitleText
import com.github.korurg.database.entity.createdAt
import com.github.korurg.database.entity.externalId
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.jackettRelease
import com.github.korurg.database.entity.jackettReleaseId
import com.github.korurg.database.entity.language
import com.github.korurg.database.entity.mediaType
import com.github.korurg.database.entity.name
import com.github.korurg.database.entity.nameKey
import com.github.korurg.database.entity.originalTitle
import com.github.korurg.database.entity.releaseYear
import com.github.korurg.database.entity.source
import com.github.korurg.database.entity.title
import com.github.korurg.database.entity.titleRow
import com.github.korurg.database.entity.updatedAt
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.desc
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * The title library: titles themselves, where they are known, how they are called and
 * which releases were picked for them.
 *
 * A title is abstract. It is deduplicated by its TMDB id when it has one and by the
 * normalized name plus year otherwise, so a Jackett-born title that later meets TMDB
 * keeps its row, its releases and its watch history. Name and description live per
 * language in [TitleText]: a language switch reuses what is already there and only the
 * missing language is fetched. The genre catalog lives in [GenreRepository]: it is
 * refreshed wholesale per language, because TMDB issues the full list in one call.
 */
class TitleRepository(private val sql: KSqlClient) {

    /**
     * Returns the title known to TMDB, creating it or updating it by media type and
     * TMDB id, and records the id itself in [TitleExternalId].
     */
    fun saveTitle(
        mediaType: MediaType,
        tmdbId: Long,
        translation: TitleTranslation,
        posterPath: String?,
        backdropPath: String?,
        releaseYear: Int?,
        voteAverage: Double?,
    ): TitleRecord {
        val now = System.currentTimeMillis()
        val existing = titleEntityByExternalId(mediaType, tmdbId.toString())
        val draft = Title {
            existing?.let { id = it.id }
            this.mediaType = mediaType
            origin = TitleOrigin.TMDB
            nameKey = nameKey(translation.title)
            this.releaseYear = releaseYear
            this.posterPath = posterPath
            this.backdropPath = backdropPath
            this.voteAverage = voteAverage
            createdAt = existing?.createdAt ?: now
            updatedAt = now
        }
        val saved = sql.saveOrInsert(existing, draft)
        saveTranslation(saved.id, translation, now)
        linkExternalId(saved.id, mediaType, EXTERNAL_SOURCE_TMDB, tmdbId.toString(), now)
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
    fun saveReleaseTitle(
        mediaType: MediaType,
        name: String,
        year: Int?,
        language: Language,
    ): TitleRecord {
        val now = System.currentTimeMillis()
        val existing = sql.createQuery(Title::class) {
            where(table.mediaType eq mediaType)
            where(table.nameKey eq nameKey(name))
            year?.let { where(table.releaseYear eq it) }
            select(table)
        }.fetchOneOrNull()
        val draft = Title {
            existing?.let { id = it.id }
            this.mediaType = mediaType
            origin = existing?.origin ?: TitleOrigin.RELEASE
            this.nameKey = nameKey(name)
            this.releaseYear = existing?.releaseYear ?: year
            createdAt = existing?.createdAt ?: now
            updatedAt = now
        }
        val saved = sql.saveOrInsert(existing, draft)
        // A release-born name is a fallback, not an override: TMDB text already stored
        // for this title stays the one the card shows.
        if (translation(saved.id, language) == null) {
            saveTranslation(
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
        return checkNotNull(titleEntity(saved.id)).toRecord()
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
        return sql.transaction {
            attachTmdbIdInTransaction(title, tmdbId)
        }
    }

    private fun attachTmdbIdInTransaction(title: TitleRecord, tmdbId: Long): TitleRecord {
        val now = System.currentTimeMillis()
        linkExternalId(title.id, title.mediaType, EXTERNAL_SOURCE_TMDB, tmdbId.toString(), now)
        val saved = sql.save(
            Title {
                id = title.id
                origin = TitleOrigin.TMDB
                updatedAt = now
            },
        ).modifiedEntity
        // `save` answers an id-only draft; the record needs the whole row.
        return checkNotNull(titleEntity(saved.id)).toRecord()
    }

    /** The entity behind an external id; used by the writers, not exposed. */
    private fun titleEntityByExternalId(mediaType: MediaType, externalId: String): Title? {
        val link = sql.createQuery(TitleExternalId::class) {
            where(table.source eq EXTERNAL_SOURCE_TMDB)
            where(table.mediaType eq mediaType)
            where(table.externalId eq externalId)
            select(table)
        }.fetchOneOrNull() ?: return null
        return titleEntity(link.title.id)
    }

    /** The entity behind a row id; used by the writers, not exposed. */
    private fun titleEntity(id: Long): Title? = sql.createQuery(Title::class) {
        where(table.id eq id)
        select(table)
    }.fetchOneOrNull()

    /**
     * The title known to [source] by [externalId], or `null` when nothing is stored.
     *
     * [mediaType] is part of the key: TMDB numbers films and series together, so the
     * same id twice is two titles.
     */
    fun byExternalId(source: String, mediaType: MediaType, externalId: String): TitleRecord? {
        val link = sql.createQuery(TitleExternalId::class) {
            where(table.source eq source)
            where(table.mediaType eq mediaType)
            where(table.externalId eq externalId)
            select(table)
        }.fetchOneOrNull() ?: return null
        return titleById(link.title.id)
    }

    /** TMDB id of a stored title, or `null` for a release-born one nobody matched yet. */
    fun tmdbId(titleId: Long): Long? = sql.createQuery(TitleExternalId::class) {
        where(table.title.id eq titleId)
        where(table.source eq EXTERNAL_SOURCE_TMDB)
        select(table)
    }.fetchOneOrNull()?.externalId?.toLongOrNull()

    /**
     * Adds or updates one language of a title. A translation is content-keyed by
     * (title, language), so the same title saved twice keeps a single row per
     * language and the English one written on Watch is not lost when Russian arrives.
     */
    fun saveTranslation(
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
            set(table.nameKey, nameKey(translation.title))
            set(table.updatedAt, now)
        }.execute()
        return saved.toRecord()
    }

    /** The entity behind a translation; used by the writer, not exposed. */
    private fun translationEntity(titleId: Long, language: Language): TitleText? = sql.createQuery(TitleText::class) {
        where(table.titleRow.id eq titleId)
        where(table.language eq language)
        select(table)
    }.fetchOneOrNull()

    fun translation(titleId: Long, language: Language): TitleTextRecord? = sql.createQuery(TitleText::class) {
        where(table.titleRow.id eq titleId)
        where(table.language eq language)
        select(table)
    }.fetchOneOrNull()?.toRecord()

    /** Every language stored for the given titles, keyed by title id and language. */
    fun translations(titleIds: Collection<Long>): Map<Long, Map<Language, TitleTextRecord>> {
        if (titleIds.isEmpty()) return emptyMap()
        return sql.createQuery(TitleText::class) {
            where(table.titleRow.id valueIn titleIds)
            select(table)
        }.execute().groupBy { it.titleRow.id }
            .mapValues { (_, rows) -> rows.associateBy({ it.language }, { it.toRecord() }) }
    }

    /** Every language stored for a title, keyed by language. */
    fun translations(titleId: Long): Map<Language, TitleTextRecord> = sql.createQuery(TitleText::class) {
        where(table.titleRow.id eq titleId)
        select(table)
    }.execute().associateBy({ it.language }, { it.toRecord() })

    /** A stored title by its normalized name and year: the release-born side of a merge. */
    fun byNameKey(mediaType: MediaType, name: String, year: Int?): TitleRecord? = sql.createQuery(Title::class) {
        where(table.mediaType eq mediaType)
        where(table.nameKey eq nameKey(name))
        year?.let { where(table.releaseYear eq it) }
        select(table)
    }.fetchOneOrNull()?.toRecord()

    fun titleById(id: Long): TitleRecord? = sql.createQuery(Title::class) {
        where(table.id eq id)
        select(table)
    }.fetchOneOrNull()?.toRecord()

    /** Titles the user watched, most recently picked first. */
    fun recentTitles(limit: Int = 50): List<TitleRecord> = sql.createQuery(Title::class) {
        orderBy(table.updatedAt.desc())
        select(table)
    }.limit(limit).execute().map { it.toRecord() }

    /** Links a release to a title; calling it twice keeps one link. */
    fun linkRelease(title: TitleRecord, release: ReleaseRecord) {
        val exists = sql.createQuery(TitleReleaseLink::class) {
            where(table.title.id eq title.id)
            where(table.jackettRelease.id eq release.id)
            select(table)
        }.fetchOneOrNull() != null
        if (exists) return
        sql.save(
            TitleReleaseLink {
                this.title { id = title.id }
                jackettRelease { id = release.id }
                createdAt = System.currentTimeMillis()
            },
        )
    }

    /**
     * Releases already linked to a title, newest first. Lets the item view offer
     * earlier finds without another Jackett round trip.
     */
    fun linkedReleases(title: TitleRecord): List<ReleaseRecord> {
        val links = sql.createQuery(TitleReleaseLink::class) {
            where(table.title.id eq title.id)
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyList()
        val releases = sql.createQuery(JackettRelease::class) {
            where(table.id valueIn links.map { it.jackettRelease.id })
            select(table)
        }.execute().associateBy { it.id }
        return links.sortedByDescending { it.createdAt }
            .mapNotNull { link -> releases[link.jackettRelease.id]?.toRecord() }
    }

    /**
     * The title a release was found for, if any: used by the home screen posters.
     *
     * Returns the whole link row rather than re-reading the title by id, because the
     * draft [TitleReleaseLink.title] is an id-only association: resolving it here
     * would give a title without its paths.
     */
    fun linkByReleaseId(jackettReleaseId: Long): TitleReleaseLink? = sql.createQuery(TitleReleaseLink::class) {
        where(table.jackettRelease.id eq jackettReleaseId)
        select(table)
    }.fetchOneOrNull()

    /**
     * Titles linked to the given [jackettReleaseIds], keyed by that id.
     *
     * Link rows come back with an id-only title (Jimmer loads associations shallowly
     * unless asked), so the titles are read once, in full, by those ids.
     */
    fun titlesByReleaseIds(jackettReleaseIds: Collection<Long>): Map<Long, TitleRecord> {
        if (jackettReleaseIds.isEmpty()) return emptyMap()
        val links = sql.createQuery(TitleReleaseLink::class) {
            where(table.jackettRelease.id valueIn jackettReleaseIds)
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyMap()
        val titleIds = links.map { it.title.id }.distinct()
        val titles = sql.createQuery(Title::class) {
            where(table.id valueIn titleIds)
            select(table)
        }.execute().associateBy { it.id }
        return links.mapNotNull { link ->
            titles[link.title.id]?.let { link.jackettRelease.id to it.toRecord() }
        }.toMap()
    }

    /** Every release id behind the given titles: the way from a title to its torrents. */
    fun releaseIdsOf(titleIds: Collection<Long>): Map<Long, List<Long>> {
        if (titleIds.isEmpty()) return emptyMap()
        return sql.createQuery(TitleReleaseLink::class) {
            where(table.title.id valueIn titleIds)
            select(table)
        }.execute().groupBy({ it.title.id }, { it.jackettRelease.id })
    }

    private fun linkExternalId(
        titleId: Long,
        mediaType: MediaType,
        source: String,
        externalId: String,
        now: Long,
    ) {
        val exists = sql.createQuery(TitleExternalId::class) {
            where(table.source eq source)
            where(table.mediaType eq mediaType)
            where(table.externalId eq externalId)
            select(table)
        }.fetchOneOrNull()
        if (exists != null) {
            if (exists.title.id != titleId) {
                // Same TMDB id can only belong to one row: the newer binding wins and
                // the old one is dropped, which is what a manual merge ends up doing.
                sql.deleteById(TitleExternalId::class, exists.id)
            } else {
                return
            }
        }
        sql.save(
            TitleExternalId {
                title { id = titleId }
                this.source = source
                this.mediaType = mediaType
                this.externalId = externalId
                createdAt = now
            },
        )
    }

    companion object {
        /** The only external source today; the column exists for the next one. */
        const val EXTERNAL_SOURCE_TMDB = "TMDB"

        /**
         * Merge key of a name: lower case, letters and digits only.
         *
         * `Dune: Part Two` and `Dune Part Two` must land on one title, while the year
         * stays a separate column because `Dune` (1984) and `Dune` (2021) differ.
         */
        fun nameKey(name: String): String = name.lowercase().filter { it.isLetterOrDigit() }
    }
}
