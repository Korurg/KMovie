package com.github.korurg.database

import com.github.korurg.database.domain.tmdb.TmdbCastRecord
import com.github.korurg.database.domain.tmdb.TmdbCrewRecord
import com.github.korurg.database.entity.tmdb.TmdbPerson
import com.github.korurg.database.entity.tmdb.TmdbTitleCast
import com.github.korurg.database.entity.tmdb.TmdbTitleCrew
import com.github.korurg.database.entity.tmdb.castOrder
import com.github.korurg.database.entity.tmdb.id
import com.github.korurg.database.entity.tmdb.tmdbPersonId
import com.github.korurg.database.entity.tmdb.tmdbTitle
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.asc
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/** Cast, crew and shared person rows of a TMDB title. */
internal class TmdbTitleCreditsRepository(private val sql: KSqlClient) {

    fun saveCredits(titleId: Long, cast: List<TmdbCastRecord>, crew: List<TmdbCrewRecord>, now: Long) {
        saveCast(titleId, cast, now)
        saveCrew(titleId, crew, now)
    }

    fun cast(titleId: Long): List<TmdbCastRecord> {
        val links = sql.createQuery(TmdbTitleCast::class) {
            where(table.tmdbTitle.id eq titleId)
            orderBy(table.castOrder.asc())
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyList()
        val persons = sql.createQuery(TmdbPerson::class) {
            where(table.id valueIn links.map { it.person.id }.distinct())
            select(table)
        }.execute().associateBy { it.id }
        return links.mapNotNull { link ->
            persons[link.person.id]?.let { person ->
                TmdbCastRecord(person.tmdbPersonId, person.name, person.profilePath, link.character)
            }
        }
    }

    fun crew(titleId: Long): List<TmdbCrewRecord> {
        val links = sql.createQuery(TmdbTitleCrew::class) {
            where(table.tmdbTitle.id eq titleId)
            orderBy(table.id.asc())
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyList()
        val persons = sql.createQuery(TmdbPerson::class) {
            where(table.id valueIn links.map { it.person.id }.distinct())
            select(table)
        }.execute().associateBy { it.id }
        return links.mapNotNull { link ->
            persons[link.person.id]?.let { person ->
                TmdbCrewRecord(person.tmdbPersonId, person.name, link.job, link.department)
            }
        }
    }

    private fun saveCast(titleId: Long, cast: List<TmdbCastRecord>, now: Long) {
        sql.createDelete(TmdbTitleCast::class) {
            where(table.tmdbTitle.id eq titleId)
        }.execute()
        cast.forEachIndexed { index, member ->
            val person = savePerson(member.personId, member.name, member.profilePath, now)
            sql.save(
                TmdbTitleCast {
                    tmdbTitle { id = titleId }
                    person { id = person.id }
                    character = member.character
                    castOrder = index
                },
            )
        }
    }

    private fun saveCrew(titleId: Long, crew: List<TmdbCrewRecord>, now: Long) {
        sql.createDelete(TmdbTitleCrew::class) {
            where(table.tmdbTitle.id eq titleId)
        }.execute()
        crew.distinctBy { Triple(it.personId, it.job, it.department) }.forEach { member ->
            val person = savePerson(member.personId, member.name, null, now)
            sql.save(
                TmdbTitleCrew {
                    tmdbTitle { id = titleId }
                    person { id = person.id }
                    job = member.job
                    department = member.department
                },
            )
        }
    }

    private fun savePerson(tmdbPersonId: Long, name: String, profilePath: String?, now: Long): TmdbPerson {
        val existing = sql.createQuery(TmdbPerson::class) {
            where(table.tmdbPersonId eq tmdbPersonId)
            select(table)
        }.fetchOneOrNull()
        return sql.saveOrInsert(
            existing,
            TmdbPerson {
                existing?.let { id = it.id }
                this.tmdbPersonId = tmdbPersonId
                this.name = name
                this.profilePath = profilePath ?: existing?.profilePath
                createdAt = existing?.createdAt ?: now
                updatedAt = now
            },
        )
    }
}
