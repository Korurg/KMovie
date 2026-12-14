package com.github.korurg.database

import com.github.korurg.database.domain.ReleaseRecord
import com.github.korurg.database.domain.TorrentRecord
import com.github.korurg.database.domain.TorrentWithRelease
import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.database.entity.ReleaseTorrentLink
import com.github.korurg.database.entity.TorrServerTorrent
import com.github.korurg.database.entity.hash
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.jackettRelease
import com.github.korurg.database.entity.releaseKey
import com.github.korurg.database.entity.torrServerTorrent
import com.github.korurg.shared.video.VideoQuality
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/**
 * Stores releases, TorrServer torrents and the link between them.
 *
 * Deduplication is by content: a release by its link, a torrent by its infohash.
 * Pressing Watch twice on the same result updates the row instead of adding a
 * second one. A torrent joined with its release is expressed as a pair of entities
 * (see [linkedByHashes]), not as a third DTO: [ReleaseTorrentLink] already holds both
 * sides as real associations.
 */
class ReleaseTorrentRepository(private val sql: KSqlClient) {

    /** Returns the stored release, creating or updating it by [releaseKey]. */
    fun saveRelease(
        releaseKey: String,
        title: String,
        tracker: String?,
        category: String?,
        sizeBytes: Long?,
        quality: VideoQuality?,
        seeders: Int?,
        peers: Int?,
        publishedAt: String?,
        releaseLink: String?,
    ): ReleaseRecord {
        val existing = releaseEntityByKey(releaseKey)
        val draft = JackettRelease {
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
        return checkNotNull(releaseEntity(sql.save(draft).modifiedEntity.id)).toRecord()
    }

    /** Returns the stored torrent, creating or updating it by [hash]. */
    fun saveTorrent(
        hash: String,
        title: String,
        category: String? = null,
        sizeBytes: Long? = null,
        poster: String? = null,
        addedAt: Long? = null,
    ): TorrentRecord {
        val existing = torrentEntityByHash(hash)
        val draft = TorrServerTorrent {
            this.hash = hash.lowercase()
            this.title = title
            this.category = category ?: existing?.category
            this.sizeBytes = sizeBytes ?: existing?.sizeBytes
            this.poster = poster ?: existing?.poster
            this.addedAt = addedAt ?: existing?.addedAt
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        }
        return checkNotNull(torrentEntity(sql.save(draft).modifiedEntity.id)).toRecord()
    }

    /** Links a release to a torrent; calling it twice keeps a single link. */
    fun link(release: ReleaseRecord, torrent: TorrentRecord) {
        val exists = sql.createQuery(ReleaseTorrentLink::class) {
            where(table.jackettRelease.id eq release.id)
            where(table.torrServerTorrent.id eq torrent.id)
            select(table)
        }.fetchOneOrNull() != null
        if (exists) return
        sql.save(
            ReleaseTorrentLink {
                jackettRelease { id = release.id }
                torrServerTorrent { id = torrent.id }
            },
        )
    }

    fun byHash(hash: String): TorrentRecord? = sql.createQuery(TorrServerTorrent::class) {
        where(table.hash eq hash.lowercase())
        select(table)
    }.fetchOneOrNull()?.toRecord()

    fun byReleaseKey(releaseKey: String): ReleaseRecord? = sql.createQuery(JackettRelease::class) {
        where(table.releaseKey eq releaseKey)
        select(table)
    }.fetchOneOrNull()?.toRecord()

    /** Every torrent hash behind the given releases. */
    fun hashesForReleases(releaseIds: Collection<Long>): List<String> {
        if (releaseIds.isEmpty()) return emptyList()
        val links = sql.createQuery(ReleaseTorrentLink::class) {
            where(table.jackettRelease.id valueIn releaseIds)
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyList()
        val torrentIds = links.map { it.torrServerTorrent.id }.distinct()
        return sql.createQuery(TorrServerTorrent::class) {
            where(table.id valueIn torrentIds)
            select(table)
        }.execute().map { it.hash }
    }

    /**
     * Torrents joined with their release, keyed by infohash. Used by the torrents
     * screen to show what TorrServer itself does not know: tracker and quality.
     */
    fun linkedByHashes(hashes: Collection<String>): Map<String, TorrentWithRelease> {
        if (hashes.isEmpty()) return emptyMap()
        val released = releasesByHashes(hashes)
        if (released.isEmpty()) return emptyMap()
        val torrents = sql.createQuery(TorrServerTorrent::class) {
            where(table.hash valueIn released.keys)
            select(table)
        }.execute().associateBy { it.hash }
        return released.mapNotNull { (hash, list) ->
            val torrent = torrents[hash] ?: return@mapNotNull null
            hash to TorrentWithRelease(torrent.toRecord(), list.first())
        }.toMap()
    }

    /**
     * Every release behind each torrent, keyed by infohash.
     *
     * One torrent can be reached through several releases (the same file offered by
     * different trackers), and only one of them may carry the TMDB link. The home
     * screen needs all of them to find a poster, while [linkedByHashes] deliberately
     * picks a single release to show in the torrent list.
     */
    fun releasesByHashes(hashes: Collection<String>): Map<String, List<ReleaseRecord>> {
        if (hashes.isEmpty()) return emptyMap()
        val normalized = hashes.map { it.lowercase() }.toSet()
        val torrents = sql.createQuery(TorrServerTorrent::class) {
            where(table.hash valueIn normalized)
            select(table)
        }.execute()
        if (torrents.isEmpty()) return emptyMap()
        val links = sql.createQuery(ReleaseTorrentLink::class) {
            where(table.torrServerTorrent.id valueIn torrents.map { it.id })
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyMap()
        val releases = sql.createQuery(JackettRelease::class) {
            where(table.id valueIn links.map { it.jackettRelease.id }.distinct())
            select(table)
        }.execute().associateBy { it.id }
        val hashById = torrents.associate { it.id to it.hash }
        return links.mapNotNull { link ->
            val hash = hashById[link.torrServerTorrent.id] ?: return@mapNotNull null
            val release = releases[link.jackettRelease.id] ?: return@mapNotNull null
            hash to release.toRecord()
        }.groupBy({ it.first }, { it.second })
    }

    /** Release entity by id, used by the writers. */
    private fun releaseEntity(id: Long): JackettRelease? = sql.createQuery(JackettRelease::class) {
        where(table.id eq id)
        select(table)
    }.fetchOneOrNull()

    /** Torrent entity by id, used by the writers. */
    private fun torrentEntity(id: Long): TorrServerTorrent? = sql.createQuery(TorrServerTorrent::class) {
        where(table.id eq id)
        select(table)
    }.fetchOneOrNull()

    private fun releaseEntityByKey(releaseKey: String): JackettRelease? = sql.createQuery(JackettRelease::class) {
        where(table.releaseKey eq releaseKey)
        select(table)
    }.fetchOneOrNull()

    private fun torrentEntityByHash(hash: String): TorrServerTorrent? = sql.createQuery(TorrServerTorrent::class) {
        where(table.hash eq hash.lowercase())
        select(table)
    }.fetchOneOrNull()
}
