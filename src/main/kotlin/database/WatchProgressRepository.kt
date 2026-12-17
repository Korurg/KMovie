package com.github.korurg.database

import com.github.korurg.database.domain.WatchProgressRecord
import com.github.korurg.database.entity.WatchProgress
import com.github.korurg.database.entity.episodeId
import com.github.korurg.database.entity.filePath
import com.github.korurg.database.entity.lastWatchedAt
import com.github.korurg.database.entity.torrentHash
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.desc
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.ne
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * Watch history and resume points, one row per torrent file.
 *
 * [markWatched] is called when a session starts and [savePosition] while it runs,
 * so the row appears in the history even if playback never reports a position
 * (a torrent that never loads, for example).
 */
class WatchProgressRepository(private val sql: KSqlClient) {

    fun find(torrentHash: String, filePath: String): WatchProgressRecord? = sql.createQuery(WatchProgress::class) {
        where(table.torrentHash eq torrentHash.lowercase())
        where(table.filePath eq filePath)
        select(table)
    }.fetchOneOrNull()?.toRecord()

    /** Progress rows for the listed torrents, keyed by infohash. */
    fun byHashes(hashes: Collection<String>): Map<String, List<WatchProgressRecord>> {
        if (hashes.isEmpty()) return emptyMap()
        val normalized = hashes.map { it.lowercase() }.toSet()
        return sql.createQuery(WatchProgress::class) {
            where(table.torrentHash valueIn normalized)
            select(table)
        }.execute().map { it.toRecord() }.groupBy { it.torrentHash }
    }

    /** The whole history, most recent first. */
    fun history(limit: Int = 200): List<WatchProgressRecord> = sql.createQuery(WatchProgress::class) {
        orderBy(table.lastWatchedAt.desc())
        select(table)
    }.limit(limit).execute().map { it.toRecord() }

    /**
     * Records the start of a session: bumps the counter and the timestamps without
     * touching the resume point, which only real playback reports can change.
     */
    fun markWatched(
        torrentHash: String,
        filePath: String,
        fileIndex: Int,
        episodeId: Long? = null,
        audioStudioId: Long? = null,
        audioTrackIndex: Int? = null,
    ): WatchProgressRecord {
        // Read-modify-write in one transaction: a parallel "playhead" write that reads
        // the same row would otherwise be overwritten by this copy.
        return sql.transaction {
            val now = System.currentTimeMillis()
            val existing = find(torrentHash, filePath)
            val draft = WatchProgress {
                this.torrentHash = torrentHash.lowercase()
                this.filePath = filePath
                this.fileIndex = fileIndex
                this.audioStudioId = audioStudioId ?: existing?.audioStudioId
                this.audioTrackIndex = audioTrackIndex ?: existing?.audioTrackIndex
                positionSeconds = existing?.positionSeconds ?: 0
                durationSeconds = existing?.durationSeconds ?: 0
                finished = existing?.finished ?: false
                this.episodeId = episodeId ?: existing?.episodeId
                watchCount = (existing?.watchCount ?: 0) + 1
                firstWatchedAt = existing?.firstWatchedAt ?: now
                lastWatchedAt = now
            }
            checkNotNull(
                sql.save(draft).modifiedEntity.let { saved -> findByHashAndPath(saved.torrentHash, saved.filePath) },
            )
        }
    }

    /**
     * Moves the playhead of one file to the episode a better parser mapped it to.
     *
     * The row is the file's own, so the position, the duration and the count are
     * untouched: only the episode it is read back as changes. A re-parse that finds no
     * file for the row leaves it alone, which is why this is called per file.
     */
    fun repointEpisode(torrentHash: String, filePath: String, episodeId: Long) {
        sql.createUpdate(WatchProgress::class) {
            where(table.torrentHash eq torrentHash.lowercase())
            where(table.filePath eq filePath)
            where(table.episodeId ne episodeId)
            set(table.episodeId, episodeId)
        }.execute()
    }

    /** Progress rows of the given episodes, keyed by episode id, most recent first. */
    fun byEpisodes(episodeIds: Collection<Long>): Map<Long, List<WatchProgressRecord>> {
        if (episodeIds.isEmpty()) return emptyMap()
        return sql.createQuery(WatchProgress::class) {
            where(table.episodeId valueIn episodeIds)
            orderBy(table.lastWatchedAt.desc())
            select(table)
        }.execute().map {
            it.toRecord()
        }.groupBy { checkNotNull(it.episodeId) { "episodeId must not be null for a row selected by episode" } }
    }

    /**
     * Stores a playhead and whether it reached the (guessed) end of the file.
     *
     * A finished file keeps its position: "finished" is a share of the length, so the
     * last minutes may well be unwatched, and the resume point is the only thing that
     * lets the user get back to them. Watching a finished file again does not clear
     * the flag, and neither does a later partial re-watch.
     */
    fun savePosition(
        torrentHash: String,
        filePath: String,
        fileIndex: Int,
        positionSeconds: Int,
        durationSeconds: Int,
        finished: Boolean,
        episodeId: Long? = null,
        audioStudioId: Long? = null,
        audioTrackIndex: Int? = null,
    ): WatchProgressRecord = sql.transaction {
        val now = System.currentTimeMillis()
        val existing = find(torrentHash, filePath)
        val watchedToEnd = finished || existing?.finished == true
        val draft = WatchProgress {
            this.torrentHash = torrentHash.lowercase()
            this.filePath = filePath
            this.fileIndex = if (fileIndex > 0) fileIndex else existing?.fileIndex ?: 0
            this.audioStudioId = audioStudioId ?: existing?.audioStudioId
            this.audioTrackIndex = audioTrackIndex ?: existing?.audioTrackIndex
            this.positionSeconds = positionSeconds.coerceAtLeast(0)
            this.durationSeconds = if (durationSeconds > 0) durationSeconds else existing?.durationSeconds ?: 0
            this.finished = watchedToEnd
            this.episodeId = episodeId ?: existing?.episodeId
            watchCount = existing?.watchCount ?: 0
            firstWatchedAt = existing?.firstWatchedAt ?: now
            lastWatchedAt = now
        }
        checkNotNull(
            sql.save(draft).modifiedEntity.let { saved -> findByHashAndPath(saved.torrentHash, saved.filePath) },
        )
    }

    /**
     * Stores only the dubbing choice of a file.
     *
     * The choice changes while the resume point stays untouched: the playhead
     * writers never know which stream the viewer settled on, and a studio guess
     * must not cost a position.
     */
    fun saveAudioChoice(
        torrentHash: String,
        filePath: String,
        fileIndex: Int,
        studioId: Long,
        trackIndex: Int?,
    ): WatchProgressRecord? {
        return sql.transaction {
            val existing = find(torrentHash, filePath) ?: return@transaction null
            val draft = WatchProgress {
                this.torrentHash = existing.torrentHash
                this.filePath = existing.filePath
                this.fileIndex = if (fileIndex > 0) fileIndex else existing.fileIndex
                this.audioStudioId = studioId
                this.audioTrackIndex = trackIndex
                this.positionSeconds = existing.positionSeconds
                this.durationSeconds = existing.durationSeconds
                this.finished = existing.finished
                this.episodeId = existing.episodeId
                watchCount = existing.watchCount
                firstWatchedAt = existing.firstWatchedAt
                lastWatchedAt = System.currentTimeMillis()
            }
            checkNotNull(
                sql.save(draft).modifiedEntity.let { saved -> findByHashAndPath(saved.torrentHash, saved.filePath) },
            )
        }
    }

    /** Whole row after a write: `save` answers an id-only draft. */
    private fun findByHashAndPath(hash: String, filePath: String): WatchProgressRecord? =
        sql.createQuery(WatchProgress::class) {
            where(table.torrentHash eq hash.lowercase())
            where(table.filePath eq filePath)
            select(table)
        }.fetchOneOrNull()?.toRecord()
}
