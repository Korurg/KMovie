package com.github.korurg.database.entity.application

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
    /** Identifier. */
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

    /**
     * The episode this file turned out to play, once the name parser resolved one.
     *
     * Deliberately not a business key and not required: the row is about the file, and
     * a parser that mapped the wrong episode must never cost the history. The series
     * block joins through it, so a re-mapping shows the progress where it belongs.
     */
    @Column(name = "episode_id")
    val episodeId: Long?

    /**
     * The studio chosen for this file, once playback (or the picker) made one.
     *
     * Like the episode, it is not a business key: a wrong guess must never cost the
     * resume point. A repeated start prefers it over the title-wide preference.
     */
    @Column(name = "audio_studio_id")
    val audioStudioId: Long?

    /**
     * 0-based index of the chosen audio track among the file's audio streams.
     *
     * Passed verbatim as VLC's `--audio-track`, which counts audio streams only —
     * the number the picker read from the probe and the player accepts are the same.
     */
    @Column(name = "audio_track_index")
    val audioTrackIndex: Int?

    /** Position seconds. */
    @Column(name = "position_seconds")
    val positionSeconds: Int

    /** Duration seconds. */
    @Column(name = "duration_seconds")
    val durationSeconds: Int

    /** Watched to the end: pressing Watch starts from the beginning again. */
    val finished: Boolean

    /** Watch count. */
    @Column(name = "watch_count")
    val watchCount: Int

    /** First watched at. */
    @Column(name = "first_watched_at")
    val firstWatchedAt: Long

    /** Last watched at. */
    @Column(name = "last_watched_at")
    val lastWatchedAt: Long
}
