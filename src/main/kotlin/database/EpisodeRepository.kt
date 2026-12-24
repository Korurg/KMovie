package com.github.korurg.database

import com.github.korurg.database.domain.application.EpisodeFileMappingRequest
import com.github.korurg.database.domain.application.EpisodeFileRecord
import com.github.korurg.database.domain.application.EpisodeKey
import com.github.korurg.database.domain.application.EpisodeRecord
import com.github.korurg.database.domain.application.EpisodeTextRecord
import com.github.korurg.database.entity.application.Episode
import com.github.korurg.database.entity.application.EpisodeFile
import com.github.korurg.database.entity.application.episode
import com.github.korurg.database.entity.application.episodeNumber
import com.github.korurg.database.entity.application.fetchBy
import com.github.korurg.database.entity.application.filePath
import com.github.korurg.database.entity.application.id
import com.github.korurg.database.entity.application.seasonNumber
import com.github.korurg.database.entity.application.title
import com.github.korurg.database.entity.application.torrentHash
import com.github.korurg.database.entity.tmdb.TmdbEpisode
import com.github.korurg.database.entity.tmdb.TmdbEpisodeTranslation
import com.github.korurg.database.entity.tmdb.TmdbSeason
import com.github.korurg.database.entity.tmdb.language
import com.github.korurg.database.entity.tmdb.season
import com.github.korurg.database.entity.tmdb.tmdbTitle
import com.github.korurg.database.mapper.toRecord
import com.github.korurg.shared.language.Language
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn
import com.github.korurg.database.entity.tmdb.episode as translationEpisode
import com.github.korurg.database.entity.tmdb.id as tmdbId
import com.github.korurg.database.entity.tmdb.seasonNumber as tmdbSeasonNumber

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
    private val titles = TitleCoreRepository(sql)

    /**
     * Stores the episodes a title is known to have, keyed by season and number.
     *
     * Called with TMDB's season list or with what the parser read out of file names;
     * calling it twice updates the rows in place, so an episode keeps its id and
     * therefore its watch history and its file mapping. When the title is linked to
     * TMDB, the row also points at its normalized TMDB episode.
     */
    @Synchronized
    fun saveEpisodes(
        titleId: Long,
        refs: Collection<EpisodeKey>,
        now: Long = System.currentTimeMillis(),
    ): List<EpisodeRecord> {
        if (refs.isEmpty()) return emptyList()
        val existing = sql.createQuery(Episode::class) {
            where(table.title.id eq titleId)
            select(
                table.fetchBy {
                    allScalarFields()
                    tmdbEpisode { allScalarFields() }
                },
            )
        }.execute().associateBy { it.seasonNumber to it.episodeNumber }
        val tmdbEpisodes = tmdbEpisodeIds(titleId, refs)
        val drafts = refs.map { ref ->
            val current = existing[ref.season to ref.episode]
            val tmdbEpisodeId = tmdbEpisodes[ref.season to ref.episode] ?: current?.tmdbEpisode?.id
            current to Episode {
                current?.let { id = it.id }
                title { id = titleId }
                seasonNumber = ref.season
                episodeNumber = ref.episode
                episodeEndNumber = ref.episodeEnd
                if (tmdbEpisodeId != null) {
                    tmdbEpisode { id = tmdbEpisodeId }
                }
                createdAt = current?.createdAt ?: now
                updatedAt = now
            }
        }
        val saved = sql.saveMixedBatch(
            drafts = drafts.map { it.second },
            isExisting = { draft -> drafts.any { it.first != null && it.second === draft } },
        )
        // `save` of an existing episode returns an id-only draft, and a freshly
        // inserted one is the same: callers use whole rows. Read them back in one
        // query instead of one query per episode (a 24-episode season was 24 round
        // trips).
        val ids = saved.map { it.id }
        return sql.createQuery(Episode::class) {
            where(table.id valueIn ids)
            select(table)
        }.execute()
            .map { it.toRecord() }
            .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber ?: Int.MAX_VALUE }))
    }

    /** Every episode row of a title, ordered as a viewer expects them. */
    fun episodesOf(titleId: Long): List<EpisodeRecord> = sql.createQuery(Episode::class) {
        where(table.title.id eq titleId)
        select(table)
    }.execute()
        .map { it.toRecord() }
        .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber ?: Int.MAX_VALUE }))

    /**
     * The episode row matching [ref], creating it when the parser found an episode
     * TMDB did not list (an extra, a split file).
     */
    @Synchronized
    fun episodeFor(titleId: Long, ref: EpisodeKey): EpisodeRecord {
        // A season-only key has no episode number: loading the season's rows and
        // matching the null number keeps it from taking every episode of the season.
        val candidates = sql.createQuery(Episode::class) {
            where(table.title.id eq titleId)
            where(table.seasonNumber eq ref.season)
            ref.episode?.let { where(table.episodeNumber eq it) }
            select(table)
        }.execute()
        val existing = candidates.firstOrNull { it.episodeNumber == ref.episode }
        if (existing != null) return existing.toRecord()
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
        mapping: EpisodeFileMappingRequest,
        now: Long = System.currentTimeMillis(),
    ): EpisodeFileRecord {
        val existing = fileMappingEntity(mapping.torrentHash, mapping.filePath)
        val draft = EpisodeFile {
            existing?.let { id = it.id }
            episode { id = mapping.episodeId }
            torrentHash = mapping.torrentHash.lowercase()
            filePath = mapping.filePath
            fileIndex = mapping.fileIndex
            resolverVersion = mapping.resolverVersion
            createdAt = existing?.createdAt ?: now
            updatedAt = now
        }
        val saved = sql.saveOrInsert(existing, draft)
        return checkNotNull(fileMappingEntity(saved.torrentHash, saved.filePath)).toRecord()
    }

    /** The mapping of one torrent file, if the parser produced one. */
    fun fileMapping(torrentHash: String, filePath: String): EpisodeFileRecord? = sql.createQuery(EpisodeFile::class) {
        where(table.torrentHash eq torrentHash.lowercase())
        where(table.filePath eq filePath)
        select(table)
    }.fetchOneOrNull()?.toRecord()

    /** Mappings of the listed torrents, keyed by infohash. */
    fun fileMappings(hashes: Collection<String>): Map<String, List<EpisodeFileRecord>> {
        if (hashes.isEmpty()) return emptyMap()
        val normalized = hashes.map { it.lowercase() }.toSet()
        return sql.createQuery(EpisodeFile::class) {
            where(table.torrentHash valueIn normalized)
            select(table)
        }.execute().map { it.toRecord() }.groupBy { it.torrentHash }
    }

    /** Mappings whose parser version is older than [version]; they are re-read. */
    fun staleMappings(hashes: Collection<String>, version: Int): List<EpisodeFileRecord> {
        if (hashes.isEmpty()) return emptyList()
        val normalized = hashes.map { it.lowercase() }.toSet()
        return sql.createQuery(EpisodeFile::class) {
            where(table.torrentHash valueIn normalized)
            select(table)
        }.execute().map { it.toRecord() }.filter { it.resolverVersion < version }
    }

    /**
     * Deletes the whole-season rows of [titleId] that no file and no name use any more.
     *
     * A season row (no episode number) is what the parser used to create for a file
     * whose name it could not read as an episode: `Sherlock.s01ep01` with no `E` gave
     * season 1 and no number, and every file of that season pointed at it. Once the
     * parser reads such a name, the files move to their own episodes and the row is
     * left behind, listed as an episode that exists nowhere. Rows that a file still
     * plays or that [watched] says were played are kept: a real season pack and a
     * remembered playhead both live in such a row.
     *
     * Numbered episodes are not touched: the parser only creates them from a file, so
     * one without a mapping is a bug of a different kind and not this repair.
     */
    fun pruneOrphanSeasonRows(titleId: Long, watched: Set<Long> = emptySet()): Int {
        val seasons = episodesOf(titleId).filter { it.episodeNumber == null }.map { it.id }
        if (seasons.isEmpty()) return 0
        val mapped = sql.createQuery(EpisodeFile::class) {
            where(table.episode.id valueIn seasons)
            select(table)
        }.execute().map { it.episode.id }.toSet()
        val dead = seasons.toSet() - mapped - watched
        if (dead.isEmpty()) return 0
        // Children go first: their rows cascade with the episode, but an explicit order
        // does not depend on that and reads as what it is.
        sql.createDelete(EpisodeFile::class) {
            where(table.episode.id valueIn dead)
        }.execute()
        sql.createDelete(Episode::class) {
            where(table.id valueIn dead)
        }.execute()
        return dead.size
    }

    /** Names and air dates of the given episodes, keyed by episode id. */
    fun texts(episodeIds: Collection<Long>, language: Language): Map<Long, EpisodeTextRecord> {
        if (episodeIds.isEmpty()) return emptyMap()
        val rows = sql.createQuery(Episode::class) {
            where(table.id valueIn episodeIds)
            select(
                table.fetchBy {
                    allScalarFields()
                    tmdbEpisode { allScalarFields() }
                },
            )
        }.execute()
        val tmdbEpisodeIds = rows.mapNotNull { it.tmdbEpisode?.id }.distinct()
        if (tmdbEpisodeIds.isEmpty()) return emptyMap()
        val translations = sql.createQuery(TmdbEpisodeTranslation::class) {
            where(table.translationEpisode.tmdbId valueIn tmdbEpisodeIds)
            where(table.language eq language)
            select(table)
        }.execute().associateBy { it.episode.id }
        return rows.mapNotNull { row ->
            val tmdbEpisode = row.tmdbEpisode ?: return@mapNotNull null
            val text = translations[tmdbEpisode.id] ?: return@mapNotNull null
            row.id to EpisodeTextRecord(
                name = text.name,
                overview = text.overview,
                airDate = tmdbEpisode.airDate,
                runtimeMinutes = tmdbEpisode.runtimeMinutes,
                stillPath = tmdbEpisode.stillPath,
            )
        }.toMap()
    }

    private fun tmdbEpisodeIds(titleId: Long, refs: Collection<EpisodeKey>): Map<Pair<Int, Int>, Long> {
        val tmdbTitleId = titles.titleEntity(titleId)?.tmdbTitle?.id ?: return emptyMap()
        val seasonNumbers = refs.map { it.season }.distinct()
        val seasons = sql.createQuery(TmdbSeason::class) {
            where(table.tmdbTitle.tmdbId eq tmdbTitleId)
            where(table.tmdbSeasonNumber valueIn seasonNumbers)
            select(table)
        }.execute().associateBy { it.seasonNumber }
        if (seasons.isEmpty()) return emptyMap()
        val seasonNumbersById = seasons.values.associate { it.id to it.seasonNumber }
        val episodes = sql.createQuery(TmdbEpisode::class) {
            where(table.season.tmdbId valueIn seasons.values.map { it.id })
            select(table)
        }.execute()
        return episodes.mapNotNull { episode ->
            val seasonNumber = seasonNumbersById[episode.season.id] ?: return@mapNotNull null
            (seasonNumber to episode.episodeNumber) to episode.id
        }.toMap()
    }

    /** The mapping entity, used by the writer. */
    private fun fileMappingEntity(torrentHash: String, filePath: String): EpisodeFile? =
        sql.createQuery(EpisodeFile::class) {
            where(table.torrentHash eq torrentHash.lowercase())
            where(table.filePath eq filePath)
            select(table)
        }.fetchOneOrNull()
}
