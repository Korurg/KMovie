package com.github.korurg.database

import com.github.korurg.database.entity.Episode
import com.github.korurg.database.entity.EpisodeFile
import com.github.korurg.database.entity.EpisodeText
import com.github.korurg.feature.episodes.domain.EpisodeRef
import com.github.korurg.database.entity.episode
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.episodeNumber
import com.github.korurg.database.entity.filePath
import com.github.korurg.database.entity.language
import com.github.korurg.database.entity.seasonNumber
import com.github.korurg.database.entity.title
import com.github.korurg.database.entity.torrentHash
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * Episodes of a title, and which torrent file plays each of them.
 *
 * Two directions are stored from two different places, and this class keeps them
 * apart: [saveEpisodes] writes what TMDB (or a release) knows the episodes to be,
 * [saveFileMapping] writes what a torrent turned out to contain. A file mapping never
 * creates an episode row that TMDB already defined — it points at it, by season and
 * number, so renaming a file or re-running the parser changes one pointer and nothing
 * else.
 */
class EpisodeRepository(private val sql: KSqlClient) {

    /**
     * Stores the episodes a title is known to have, keyed by season and number.
     *
     * Called with TMDB's season list or with what the parser read out of file names;
     * calling it twice updates the rows in place, so an episode keeps its id and
     * therefore its watch history and its file mapping.
     */
    fun saveEpisodes(titleId: Long, refs: Collection<EpisodeRef>, now: Long = System.currentTimeMillis()): List<Episode> {
        if (refs.isEmpty()) return emptyList()
        val existing = episodesOf(titleId)
            .associateBy { it.seasonNumber to it.episodeNumber }
        val drafts = refs.map { ref ->
            val current = existing[ref.season to ref.episode]
            current to Episode {
                current?.let { id = it.id }
                title { id = titleId }
                seasonNumber = ref.season
                episodeNumber = ref.episode
                episodeEndNumber = ref.episodeEnd
                createdAt = current?.createdAt ?: now
                updatedAt = now
            }
        }
        val saved = sql.saveMixedBatch(
            drafts = drafts.map { it.second },
            isExisting = { draft -> drafts.any { it.first != null && it.second === draft } },
        )
        // `save` of an existing episode returns an id-only draft, and a freshly
        // inserted one is read back for the same reason: callers use whole rows.
        return saved.mapNotNull { row ->
            val episodeId = row.id
            sql.createQuery(Episode::class) {
                where(table.id eq episodeId)
                select(table)
            }.fetchOneOrNull()
        }.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber ?: Int.MAX_VALUE }))
    }

    /** Every episode row of a title, ordered as a viewer expects them. */
    fun episodesOf(titleId: Long): List<Episode> = sql.createQuery(Episode::class) {
        where(table.title.id eq titleId)
        select(table)
    }.execute()
        .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber ?: Int.MAX_VALUE }))

    /**
     * The episode row matching [ref], creating it when the parser found an episode
     * TMDB did not list (an extra, a split file).
     */
    fun episodeFor(titleId: Long, ref: EpisodeRef): Episode {
        val existing = sql.createQuery(Episode::class) {
            where(table.title.id eq titleId)
            where(table.seasonNumber eq ref.season)
            ref.episode?.let { where(table.episodeNumber eq it) }
            select(table)
        }.fetchOneOrNull()
        if (existing != null) return existing
        return saveEpisodes(titleId, listOf(ref)).first()
    }

    /**
     * Points a torrent file at an episode.
     *
     * The file side of the pair never changes, so mapping the same file twice updates
     * its episode instead of adding a row; the reverse — one file for a range — is
     * represented by the episode's own [Episode.episodeEndNumber].
     */
    fun saveFileMapping(
        episodeId: Long,
        torrentHash: String,
        filePath: String,
        fileIndex: Int,
        resolverVersion: Int,
        now: Long = System.currentTimeMillis(),
    ): EpisodeFile {
        val existing = fileMapping(torrentHash, filePath)
        val draft = EpisodeFile {
            existing?.let { id = it.id }
            episode { id = episodeId }
            this.torrentHash = torrentHash.lowercase()
            this.filePath = filePath
            this.fileIndex = fileIndex
            this.resolverVersion = resolverVersion
            createdAt = existing?.createdAt ?: now
            updatedAt = now
        }
        return sql.saveOrInsert(existing, draft)
    }

    /** The mapping of one torrent file, if the parser produced one. */
    fun fileMapping(torrentHash: String, filePath: String): EpisodeFile? =
        sql.createQuery(EpisodeFile::class) {
            where(table.torrentHash eq torrentHash.lowercase())
            where(table.filePath eq filePath)
            select(table)
        }.fetchOneOrNull()

    /** Mappings of the listed torrents, keyed by infohash. */
    fun fileMappings(hashes: Collection<String>): Map<String, List<EpisodeFile>> {
        if (hashes.isEmpty()) return emptyMap()
        val normalized = hashes.map { it.lowercase() }.toSet()
        return sql.createQuery(EpisodeFile::class) {
            where(table.torrentHash valueIn normalized)
            select(table)
        }.execute().groupBy { it.torrentHash }
    }

    /** Mappings whose parser version is older than [version]; they are re-read. */
    fun staleMappings(hashes: Collection<String>, version: Int): List<EpisodeFile> {
        if (hashes.isEmpty()) return emptyList()
        val normalized = hashes.map { it.lowercase() }.toSet()
        return sql.createQuery(EpisodeFile::class) {
            where(table.torrentHash valueIn normalized)
            select(table)
        }.execute().filter { it.resolverVersion < version }
    }

    /** Names and air dates of the given episodes, keyed by episode id. */
    fun texts(episodeIds: Collection<Long>, language: com.github.korurg.shared.language.Language): Map<Long, EpisodeText> {
        if (episodeIds.isEmpty()) return emptyMap()
        return sql.createQuery(EpisodeText::class) {
            where(table.episode.id valueIn episodeIds)
            where(table.language eq language)
            select(table)
        }.execute().associateBy { it.episode.id }
    }

    /** Stores one language's name and air date for an episode; TMDB is the only writer. */
    fun saveText(
        episodeId: Long,
        language: com.github.korurg.shared.language.Language,
        name: String?,
        overview: String?,
        airDate: String?,
        runtimeMinutes: Int?,
        stillPath: String? = null,
        now: Long = System.currentTimeMillis(),
    ): EpisodeText {
        val existing = sql.createQuery(EpisodeText::class) {
            where(table.episode.id eq episodeId)
            where(table.language eq language)
            select(table)
        }.fetchOneOrNull()
        val draft = EpisodeText {
            existing?.let { id = it.id }
            episode { id = episodeId }
            this.language = language
            this.name = name
            this.overview = overview
            this.airDate = airDate
            this.runtimeMinutes = runtimeMinutes
            this.stillPath = stillPath
            updatedAt = now
        }
        return sql.saveOrInsert(existing, draft)
    }
}
