package com.github.korurg.database

import com.github.korurg.database.entity.WatchProgress
import com.github.korurg.database.entity.filePath
import com.github.korurg.database.entity.episodeId
import com.github.korurg.database.entity.lastWatchedAt
import com.github.korurg.database.entity.torrentHash
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.desc
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * Watch history and resume points, one row per torrent file.
 *
 * [markWatched] is called when a session starts and [savePosition] while it runs,
 * so the row appears in the history even if playback never reports a position
 * (a torrent that never loads, for example).
 */
class WatchProgressRepository(private val sql: KSqlClient) {

    fun find(torrentHash: String, filePath: String): WatchProgress? =
        sql.createQuery(WatchProgress::class) {
            where(table.torrentHash eq torrentHash.lowercase())
            where(table.filePath eq filePath)
            select(table)
        }.fetchOneOrNull()

    /** Progress rows for the listed torrents, keyed by infohash. */
    fun byHashes(hashes: Collection<String>): Map<String, List<WatchProgress>> {
        if (hashes.isEmpty()) return emptyMap()
        val normalized = hashes.map { it.lowercase() }.toSet()
        return sql.createQuery(WatchProgress::class) {
            where(table.torrentHash valueIn normalized)
            select(table)
        }.execute().groupBy { it.torrentHash }
    }

    /** The whole history, most recent first. */
    fun history(limit: Int = 200): List<WatchProgress> = sql.createQuery(WatchProgress::class) {
        orderBy(table.lastWatchedAt.desc())
        select(table)
    }.limit(limit).execute()

    /**
     * Records the start of a session: bumps the counter and the timestamps without
     * touching the resume point, which only real playback reports can change.
     */
    fun markWatched(
        torrentHash: String,
        filePath: String,
        fileIndex: Int,
        episodeId: Long? = null,
    ): WatchProgress {
        val now = System.currentTimeMillis()
        val existing = find(torrentHash, filePath)
        val draft = WatchProgress {
            this.torrentHash = torrentHash.lowercase()
            this.filePath = filePath
            this.fileIndex = fileIndex
            positionSeconds = existing?.positionSeconds ?: 0
            durationSeconds = existing?.durationSeconds ?: 0
            finished = existing?.finished ?: false
            this.episodeId = episodeId ?: existing?.episodeId
            watchCount = (existing?.watchCount ?: 0) + 1
            firstWatchedAt = existing?.firstWatchedAt ?: now
            lastWatchedAt = now
        }
        return sql.save(draft).modifiedEntity
    }

    /** Progress rows of one episode's files, across every torrent. */
    fun byEpisode(episodeId: Long): List<WatchProgress> = sql.createQuery(WatchProgress::class) {
        where(table.episodeId eq episodeId)
        orderBy(table.lastWatchedAt.desc())
        select(table)
    }.execute()

    /** Progress rows of the given episodes, keyed by episode id, most recent first. */
    fun byEpisodes(episodeIds: Collection<Long>): Map<Long, List<WatchProgress>> {
        if (episodeIds.isEmpty()) return emptyMap()
        return sql.createQuery(WatchProgress::class) {
            where(table.episodeId valueIn episodeIds)
            orderBy(table.lastWatchedAt.desc())
            select(table)
        }.execute().groupBy { it.episodeId!! }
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
    ): WatchProgress {
        val now = System.currentTimeMillis()
        val existing = find(torrentHash, filePath)
        val watchedToEnd = finished || existing?.finished == true
        val draft = WatchProgress {
            this.torrentHash = torrentHash.lowercase()
            this.filePath = filePath
            this.fileIndex = if (fileIndex > 0) fileIndex else existing?.fileIndex ?: 0
            this.positionSeconds = positionSeconds.coerceAtLeast(0)
            this.durationSeconds = if (durationSeconds > 0) durationSeconds else existing?.durationSeconds ?: 0
            this.finished = watchedToEnd
            this.episodeId = episodeId ?: existing?.episodeId
            watchCount = existing?.watchCount ?: 0
            firstWatchedAt = existing?.firstWatchedAt ?: now
            lastWatchedAt = now
        }
        return sql.save(draft).modifiedEntity
    }
}
