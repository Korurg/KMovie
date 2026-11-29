package com.github.korurg.database.entity

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/**
 * Where the user stopped watching a file, and that they watched it at all.
 *
 * One row per torrent file doubles as the watch history and as the resume point:
 * the pair ([torrentHash], [filePath]) is the business key. TorrServer's file id is
 * a sorted position and can move when the file list changes, so the path identifies
 * the file and the id is only a hint for the current session.
 */
@Entity
@Table(name = "watch_progress")
interface WatchProgress {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Infohash, lowercase hex. */
    @Key
    @Column(name = "torrent_hash")
    val torrentHash: String

    /** Path inside the torrent, as TorrServer reports it. The real file identity. */
    @Key
    @Column(name = "file_path")
    val filePath: String

    /** Last known file id for the path; `0` when the file list was not available. */
    @Column(name = "file_index")
    val fileIndex: Int

    @Column(name = "position_seconds")
    val positionSeconds: Int

    @Column(name = "duration_seconds")
    val durationSeconds: Int

    /** Watched to the end: pressing Watch starts from the beginning again. */
    val finished: Boolean

    @Column(name = "watch_count")
    val watchCount: Int

    @Column(name = "first_watched_at")
    val firstWatchedAt: Long

    @Column(name = "last_watched_at")
    val lastWatchedAt: Long
}
