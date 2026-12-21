package com.github.korurg.database.entity.application

import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/**
 * Link between a Jackett release and the TorrServer torrent it became.
 *
 * One torrent can back several releases (the same file offered by different trackers
 * or voice-over groups), so the relation is a join table rather than a foreign key on
 * either side. Both ends are real associations, so a screen can move from a torrent to
 * its release in one query instead of joining ids by hand; the pair is the business
 * key, so saving the same pair twice is idempotent.
 */
@Entity
@Table(name = "release_torrent")
interface ReleaseTorrentLink {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Jackett release. */
    @Key
    @ManyToOne
    @JoinColumn(name = "jackett_release_id")
    val jackettRelease: JackettRelease

    /** Torr server torrent. */
    @Key
    @ManyToOne
    @JoinColumn(name = "torrserver_torrent_id")
    val torrServerTorrent: TorrServerTorrent
}
