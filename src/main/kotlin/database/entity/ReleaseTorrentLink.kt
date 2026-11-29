package com.github.korurg.database.entity

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/**
 * Link between a Jackett release and the TorrServer torrent it became.
 *
 * One torrent can back several releases (the same file offered by different
 * trackers or voice-over groups), so the relation is a plain join table rather
 * than a foreign key on either side. The pair is the business key: saving the
 * same pair twice is idempotent.
 */
@Entity
@Table(name = "release_torrent")
interface ReleaseTorrentLink {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    @Key
    @Column(name = "jackett_release_id")
    val jackettReleaseId: Long

    @Key
    @Column(name = "torrserver_torrent_id")
    val torrServerTorrentId: Long
}
