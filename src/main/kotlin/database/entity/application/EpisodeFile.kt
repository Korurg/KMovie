package com.github.korurg.database.entity.application

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/**
 * Which torrent file plays which [Episode].
 *
 * The pair ([torrentHash], [filePath]) is the file's identity, exactly as in
 * `watch_progress`: TorrServer's file id is a sorted position and moves when the file
 * list changes, so the path identifies the file and [fileIndex] is only a hint for the
 * current session. A re-parse updates the episode side of the row, never the file side.
 *
 * [resolverVersion] records which parser produced the mapping, so an improved parser
 * re-reads only the rows it does not trust.
 */
@Entity
@Table(name = "episode_file")
interface EpisodeFile {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Episode. */
    @Key
    @ManyToOne
    @JoinColumn(name = "episode_id")
    val episode: Episode

    @Key
    @Column(name = "torrent_hash")
    val torrentHash: String

    @Key
    @Column(name = "file_path")
    val filePath: String

    @Column(name = "file_index")
    val fileIndex: Int

    @Column(name = "resolver_version")
    val resolverVersion: Int

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
