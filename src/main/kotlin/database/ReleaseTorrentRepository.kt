package com.github.korurg.database

import com.github.korurg.database.domain.application.ReleaseRecord
import com.github.korurg.database.domain.application.ReleaseSaveRequest
import com.github.korurg.database.domain.application.TorrentRecord
import com.github.korurg.database.domain.application.TorrentSaveRequest
import com.github.korurg.database.domain.application.TorrentWithRelease
import com.github.korurg.database.entity.application.JackettRelease
import com.github.korurg.database.entity.application.ReleaseTorrentLink
import com.github.korurg.database.entity.application.TorrServerTorrent
import com.github.korurg.database.entity.application.hash
import com.github.korurg.database.entity.application.id
import com.github.korurg.database.entity.application.jackettRelease
import com.github.korurg.database.entity.application.releaseKey
import com.github.korurg.database.entity.application.torrServerTorrent
import com.github.korurg.database.mapper.toRecord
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

    /** Returns the stored release, creating or updating it by [ReleaseSaveRequest.releaseKey]. */
    fun saveRelease(request: ReleaseSaveRequest): ReleaseRecord {
        val existing = sql.createQuery(JackettRelease::class) {
            where(table.releaseKey eq request.releaseKey)
            select(table)
        }.fetchOneOrNull()
        val draft = JackettRelease {
            releaseKey = request.releaseKey
            title = request.title
            tracker = request.tracker
            category = request.category
            sizeBytes = request.sizeBytes
            quality = request.quality
            seeders = request.seeders
            peers = request.peers
            publishedAt = request.publishedAt
            releaseLink = request.releaseLink
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        }
        return checkNotNull(releaseEntity(sql.save(draft).modifiedEntity.id)).toRecord()
    }

    /** Returns the stored torrent, creating or updating it by [TorrentSaveRequest.hash]. */
    fun saveTorrent(request: TorrentSaveRequest): TorrentRecord {
        val existing = sql.createQuery(TorrServerTorrent::class) {
            where(table.hash eq request.hash.lowercase())
            select(table)
        }.fetchOneOrNull()
        val draft = TorrServerTorrent {
            hash = request.hash.lowercase()
            title = request.title
            category = request.category ?: existing?.category
            sizeBytes = request.sizeBytes ?: existing?.sizeBytes
            poster = request.poster ?: existing?.poster
            addedAt = request.addedAt ?: existing?.addedAt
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
}
