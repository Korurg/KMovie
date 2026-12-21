package com.github.korurg.database.entity.application

import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/**
 * A torrent as TorrServer knows it.
 *
 * TorrServer has no numeric id for torrents, so [hash] is the identity: the infohash
 * is the only stable key the server offers (`POST /torrents` addresses torrents by
 * `hash`). [title] is kept separately from the Jackett title because TorrServer
 * reports its own name, often the `dn` field of the magnet.
 *
 * [hash] is `@Key`: saving the same torrent twice updates the existing row instead
 * of creating a second one.
 */
@Entity
@Table(name = "torrserver_torrent")
interface TorrServerTorrent {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Infohash, lowercase hex. Unique. */
    @Key
    val hash: String

    val title: String

    /** Category. */
    val category: String?

    /** Size bytes. */
    val sizeBytes: Long?

    /** Poster. */
    val poster: String?

    /** `timestamp` the server reports for the torrent. */
    val addedAt: Long?

    /** Created at. */
    val createdAt: Long
}
