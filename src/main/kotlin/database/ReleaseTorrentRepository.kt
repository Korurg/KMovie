package com.github.korurg.database

import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.database.entity.ReleaseTorrentLink
import com.github.korurg.database.entity.TorrServerTorrent
import com.github.korurg.database.entity.hash
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.jackettReleaseId
import com.github.korurg.database.entity.releaseKey
import com.github.korurg.database.entity.torrServerTorrentId
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/** A torrent row joined with the release it came from, for the torrents screen. */
data class LinkedTorrent(
    val torrent: TorrServerTorrent,
    val release: JackettRelease,
)

/**
 * Stores releases, TorrServer torrents and the link between them.
 *
 * Deduplication is by content: a release by its link, a torrent by its infohash.
 * Pressing Watch twice on the same result updates the row instead of adding a
 * second one.
 */
class ReleaseTorrentRepository(private val sql: KSqlClient) {

    /** Returns the stored release, creating or updating it by [releaseKey]. */
    fun saveRelease(
        releaseKey: String,
        title: String,
        tracker: String?,
        category: String?,
        sizeBytes: Long?,
        quality: String?,
        seeders: Int?,
        peers: Int?,
        publishedAt: String?,
        releaseLink: String?,
    ): JackettRelease {
        val existing = byReleaseKey(releaseKey)
        val draft = JackettRelease {
            id = existing?.id ?: 0
            this.releaseKey = releaseKey
            this.title = title
            this.tracker = tracker
            this.category = category
            this.sizeBytes = sizeBytes
            this.quality = quality
            this.seeders = seeders
            this.peers = peers
            this.publishedAt = publishedAt
            this.releaseLink = releaseLink
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        }
        return sql.save(draft).modifiedEntity
    }

    /** Returns the stored torrent, creating or updating it by [hash]. */
    fun saveTorrent(
        hash: String,
        title: String,
        category: String? = null,
        sizeBytes: Long? = null,
        poster: String? = null,
        addedAt: Long? = null,
    ): TorrServerTorrent {
        val existing = byHash(hash)
        val draft = com.github.korurg.database.entity.TorrServerTorrent {
            id = existing?.id ?: 0
            this.hash = hash.lowercase()
            this.title = title
            this.category = category ?: existing?.category
            this.sizeBytes = sizeBytes ?: existing?.sizeBytes
            this.poster = poster ?: existing?.poster
            this.addedAt = addedAt ?: existing?.addedAt
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        }
        return sql.save(draft).modifiedEntity
    }

    /** Links a release to a torrent; calling it twice keeps a single link. */
    fun link(release: JackettRelease, torrent: TorrServerTorrent) {
        val exists = sql.createQuery(ReleaseTorrentLink::class) {
            where(table.jackettReleaseId eq release.id)
            where(table.torrServerTorrentId eq torrent.id)
            select(table)
        }.fetchOneOrNull() != null
        if (exists) return
        sql.save(
            ReleaseTorrentLink {
                jackettReleaseId = release.id
                torrServerTorrentId = torrent.id
            }
        )
    }

    fun byHash(hash: String): TorrServerTorrent? = sql.createQuery(TorrServerTorrent::class) {
        where(table.hash eq hash.lowercase())
        select(table)
    }.fetchOneOrNull()

    fun byReleaseKey(releaseKey: String): JackettRelease? = sql.createQuery(JackettRelease::class) {
        where(table.releaseKey eq releaseKey)
        select(table)
    }.fetchOneOrNull()

    /**
     * Torrents joined with their release, keyed by infohash. Used by the torrents
     * screen to show what TorrServer itself does not know: tracker and quality.
     */
    fun linkedByHashes(hashes: Collection<String>): Map<String, LinkedTorrent> {
        if (hashes.isEmpty()) return emptyMap()
        val normalized = hashes.map { it.lowercase() }.toSet()

        val torrents = sql.createQuery(TorrServerTorrent::class) {
            where(table.hash valueIn normalized)
            select(table)
        }.execute()
        if (torrents.isEmpty()) return emptyMap()

        val links = sql.createQuery(ReleaseTorrentLink::class) {
            where(table.torrServerTorrentId valueIn torrents.map { it.id })
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyMap()
        val releases = sql.createQuery(JackettRelease::class) {
            where(table.id valueIn links.map { it.jackettReleaseId })
            select(table)
        }.execute().associateBy { it.id }

        return torrents.mapNotNull { torrent ->
            val link = links.firstOrNull { it.torrServerTorrentId == torrent.id } ?: return@mapNotNull null
            val release = releases[link.jackettReleaseId] ?: return@mapNotNull null
            torrent.hash to LinkedTorrent(torrent, release)
        }.toMap()
    }
}
