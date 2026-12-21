package com.github.korurg.database

import com.github.korurg.database.domain.application.ReleaseRecord
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleReleaseLinkRecord
import com.github.korurg.database.entity.application.JackettRelease
import com.github.korurg.database.entity.application.Title
import com.github.korurg.database.entity.application.TitleReleaseLink
import com.github.korurg.database.entity.application.id
import com.github.korurg.database.entity.application.jackettRelease
import com.github.korurg.database.entity.application.title
import com.github.korurg.database.mapper.toRecord
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/** Release-to-title links, shared by the title repositories. */
internal class TitleReleaseLinkRepository(private val sql: KSqlClient) {

    fun linkRelease(title: TitleRecord, release: ReleaseRecord) {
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

    fun linkedReleases(title: TitleRecord): List<ReleaseRecord> {
        val links = sql.createQuery(TitleReleaseLink::class) {
            where(table.title.id eq title.id)
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyList()
        val releases = sql.createQuery(JackettRelease::class) {
            where(table.id valueIn links.map { it.jackettRelease.id })
            select(table)
        }.execute().associateBy { it.id }
        val sorted = links.toMutableList()
        for (i in 1 until sorted.size) {
            val current = sorted[i]
            var j = i
            while (j > 0 && sorted[j - 1].createdAt < current.createdAt) {
                sorted[j] = sorted[j - 1]
                j--
            }
            sorted[j] = current
        }
        val result = ArrayList<ReleaseRecord>(sorted.size)
        for (link in sorted) {
            val release = releases[link.jackettRelease.id]
            if (release != null) result.add(release.toRecord())
        }
        return result
    }

    fun linkByReleaseId(jackettReleaseId: Long): TitleReleaseLinkRecord? = sql.createQuery(TitleReleaseLink::class) {
        where(table.jackettRelease.id eq jackettReleaseId)
        select(table)
    }.fetchOneOrNull()?.toRecord()

    fun titlesByReleaseIds(jackettReleaseIds: Collection<Long>): Map<Long, TitleRecord> {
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
        }.execute()
        val records = TitleCoreRepository(sql).records(titles).associateBy { it.id }
        return links.mapNotNull { link ->
            records[link.title.id]?.let { link.jackettRelease.id to it }
        }.toMap()
    }

    fun releaseIdsOf(titleIds: Collection<Long>): Map<Long, List<Long>> {
        if (titleIds.isEmpty()) return emptyMap()
        return sql.createQuery(TitleReleaseLink::class) {
            where(table.title.id valueIn titleIds)
            select(table)
        }.execute().groupBy({ it.title.id }, { it.jackettRelease.id })
    }
}
