package com.github.korurg.database

import com.github.korurg.database.domain.application.ReleaseRecord
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleReleaseLinkRecord
import com.github.korurg.database.domain.application.TitleTextRecord
import com.github.korurg.database.domain.application.TitleTranslation
import com.github.korurg.database.domain.application.TorrentWithRelease
import com.github.korurg.shared.language.Language
import org.babyfish.jimmer.sql.kt.KSqlClient

/** Release links and translations of titles, exposed to feature services. */
class TitleLinksRepository(client: KSqlClient) {
    private val links = TitleReleaseLinkRepository(client)
    private val texts = TitleTextRepository(client)
    private val releases = ReleaseTorrentRepository(client)

    /** Links a release to a title; calling it twice keeps one link. */
    fun linkRelease(title: TitleRecord, release: ReleaseRecord) = links.linkRelease(title, release)

    /** Releases already linked to a title, newest first. */
    fun linkedReleases(title: TitleRecord): List<ReleaseRecord> = links.linkedReleases(title)

    /** The link row of a release, if it was linked to a title. */
    fun linkByReleaseId(jackettReleaseId: Long): TitleReleaseLinkRecord? = links.linkByReleaseId(jackettReleaseId)

    /** Titles linked to the given release ids, keyed by that id. */
    fun titlesByReleaseIds(jackettReleaseIds: Collection<Long>): Map<Long, TitleRecord> =
        links.titlesByReleaseIds(jackettReleaseIds)

    /** Every release id behind the given titles. */
    fun releaseIdsOf(titleIds: Collection<Long>): Map<Long, List<Long>> = links.releaseIdsOf(titleIds)

    /** Torrent hashes behind [titleId], or an empty list when it has no releases. */
    fun torrentHashesOf(titleId: Long): List<String> {
        val releaseIds = releaseIdsOf(listOf(titleId))[titleId].orEmpty()
        if (releaseIds.isEmpty()) return emptyList()
        return releases.hashesForReleases(releaseIds)
    }

    /** Torrents and releases the library holds for [titleId], keyed by hash internally. */
    fun linkedTorrentsOf(titleId: Long): List<TorrentWithRelease> {
        val hashes = torrentHashesOf(titleId)
        if (hashes.isEmpty()) return emptyList()
        return releases.linkedByHashes(hashes).values.toList()
    }

    /** Adds or updates one language of a title. */
    fun saveTranslation(
        titleId: Long,
        translation: TitleTranslation,
        now: Long = System.currentTimeMillis(),
    ): TitleTextRecord = texts.saveTranslation(titleId, translation, now)

    /** One language's name and description of a title. */
    fun translation(titleId: Long, language: Language): TitleTextRecord? = texts.translation(titleId, language)

    /** Every language stored for the given titles, keyed by title id and language. */
    fun translations(titleIds: Collection<Long>): Map<Long, Map<Language, TitleTextRecord>> =
        texts.translations(titleIds)

    /** Every language stored for a title, keyed by language. */
    fun translations(titleId: Long): Map<Language, TitleTextRecord> = texts.translations(titleId)
}
