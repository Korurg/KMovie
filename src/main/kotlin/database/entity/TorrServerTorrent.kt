package com.github.korurg.database.entity

import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Table

/**
 * A torrent as TorrServer knows it.
 *
 * TorrServer has no numeric id for torrents, so [hash] is the identity: the infohash
 * is the only stable key the server offers (`POST /torrents` addresses torrents by
 * `hash`). [title] is kept separately from the Jackett title because TorrServer
 * reports its own name, often the `dn` field of the magnet.
 */
@Entity
@Table(name = "torrserver_torrent")
interface TorrServerTorrent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Infohash, lowercase hex. Unique. */
    val hash: String

    val title: String

    val category: String?

    val sizeBytes: Long?

    val poster: String?

    /** `timestamp` the server reports for the torrent. */
    val addedAt: Long?

    val createdAt: Long
}
