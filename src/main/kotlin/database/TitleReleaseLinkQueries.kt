package com.github.korurg.database

import com.github.korurg.database.domain.ReleaseRecord
import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.entity.JackettRelease
import com.github.korurg.database.entity.Title
import com.github.korurg.database.entity.TitleReleaseLink
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.jackettRelease
import com.github.korurg.database.entity.title
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/** Links a release to a title; calling it twice keeps one link. */
fun TitleRepository.linkRelease(title: TitleRecord, release: ReleaseRecord) {
    val exists = sql.createQuery(TitleReleaseLink::class) {
        where(table.title.id eq title.id)
        where(table.jackettRelease.id eq release.id)
        select(table)
    }.fetchOneOrNull() != null
    if (exists) return
    sql.save(
        TitleReleaseLink {
            this.title { id = title.id }
            jackettRelease { id = release.id }
            createdAt = System.currentTimeMillis()
        },
    )
}

/**
 * Releases already linked to a title, newest first. Lets the item view offer
 * earlier finds without another Jackett round trip.
 */
fun TitleRepository.linkedReleases(title: TitleRecord): List<ReleaseRecord> {
    val links = sql.createQuery(TitleReleaseLink::class) {
        where(table.title.id eq title.id)
        select(table)
    }.execute()
    if (links.isEmpty()) return emptyList()
    val releases = sql.createQuery(JackettRelease::class) {
        where(table.id valueIn links.map { it.jackettRelease.id })
        select(table)
    }.execute().associateBy { it.id }
    return links.sortedByDescending { it.createdAt }
        .mapNotNull { link -> releases[link.jackettRelease.id]?.toRecord() }
}

/**
 * The title a release was found for, if any: used by the home screen posters.
 *
 * Returns the whole link row rather than re-reading the title by id, because the
 * draft [TitleReleaseLink.title] is an id-only association: resolving it here
 * would give a title without its paths.
 */
fun TitleRepository.linkByReleaseId(jackettReleaseId: Long): TitleReleaseLink? =
    sql.createQuery(TitleReleaseLink::class) {
        where(table.jackettRelease.id eq jackettReleaseId)
        select(table)
    }.fetchOneOrNull()

/**
 * Titles linked to the given [jackettReleaseIds], keyed by that id.
 *
 * Link rows come back with an id-only title (Jimmer loads associations shallowly
 * unless asked), so the titles are read once, in full, by those ids.
 */
fun TitleRepository.titlesByReleaseIds(jackettReleaseIds: Collection<Long>): Map<Long, TitleRecord> {
    if (jackettReleaseIds.isEmpty()) return emptyMap()
    val links = sql.createQuery(TitleReleaseLink::class) {
        where(table.jackettRelease.id valueIn jackettReleaseIds)
        select(table)
    }.execute()
    if (links.isEmpty()) return emptyMap()
    val titleIds = links.map { it.title.id }.distinct()
    val titles = sql.createQuery(Title::class) {
        where(table.id valueIn titleIds)
        select(table)
    }.execute().associateBy { it.id }
    return links.mapNotNull { link ->
        titles[link.title.id]?.let { link.jackettRelease.id to it.toRecord() }
    }.toMap()
}

/** Every release id behind the given titles: the way from a title to its torrents. */
fun TitleRepository.releaseIdsOf(titleIds: Collection<Long>): Map<Long, List<Long>> {
    if (titleIds.isEmpty()) return emptyMap()
    return sql.createQuery(TitleReleaseLink::class) {
        where(table.title.id valueIn titleIds)
        select(table)
    }.execute().groupBy({ it.title.id }, { it.jackettRelease.id })
}
