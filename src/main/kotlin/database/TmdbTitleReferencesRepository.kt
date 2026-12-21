package com.github.korurg.database

import com.github.korurg.database.domain.tmdb.TmdbCompanyRecord
import com.github.korurg.database.domain.tmdb.TmdbCountryRecord
import com.github.korurg.database.domain.tmdb.TmdbSpokenLanguageRecord
import com.github.korurg.database.entity.tmdb.TmdbCompany
import com.github.korurg.database.entity.tmdb.TmdbCountry
import com.github.korurg.database.entity.tmdb.TmdbSpokenLanguage
import com.github.korurg.database.entity.tmdb.TmdbTitleCompany
import com.github.korurg.database.entity.tmdb.TmdbTitleCountry
import com.github.korurg.database.entity.tmdb.TmdbTitleSpokenLanguage
import com.github.korurg.database.entity.tmdb.id
import com.github.korurg.database.entity.tmdb.isoCode
import com.github.korurg.database.entity.tmdb.position
import com.github.korurg.database.entity.tmdb.tmdbCompanyId
import com.github.korurg.database.entity.tmdb.tmdbTitle
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.asc
import org.babyfish.jimmer.sql.kt.ast.expression.eq
import org.babyfish.jimmer.sql.kt.ast.expression.valueIn

/** Country, company and spoken-language links of a TMDB title. */
internal class TmdbTitleReferencesRepository(private val sql: KSqlClient) {

    fun saveReferences(
        titleId: Long,
        countries: List<TmdbCountryRecord>,
        companies: List<TmdbCompanyRecord>,
        spokenLanguages: List<TmdbSpokenLanguageRecord>,
        now: Long,
    ) {
        saveCountries(titleId, countries)
        saveCompanies(titleId, companies, now)
        saveSpokenLanguages(titleId, spokenLanguages)
    }

    fun countries(titleId: Long): List<TmdbCountryRecord> {
        val links = sql.createQuery(TmdbTitleCountry::class) {
            where(table.tmdbTitle.id eq titleId)
            orderBy(table.position.asc())
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyList()
        val countries = sql.createQuery(TmdbCountry::class) {
            where(table.id valueIn links.map { it.country.id }.distinct())
            select(table)
        }.execute().associateBy { it.id }
        return links.mapNotNull { link ->
            countries[link.country.id]?.let { country -> TmdbCountryRecord(country.isoCode, country.name) }
        }
    }

    fun companies(titleId: Long): List<TmdbCompanyRecord> {
        val links = sql.createQuery(TmdbTitleCompany::class) {
            where(table.tmdbTitle.id eq titleId)
            orderBy(table.position.asc())
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyList()
        val companies = sql.createQuery(TmdbCompany::class) {
            where(table.id valueIn links.map { it.company.id }.distinct())
            select(table)
        }.execute().associateBy { it.id }
        return links.mapNotNull { link ->
            companies[link.company.id]?.let { company ->
                TmdbCompanyRecord(company.tmdbCompanyId, company.name, company.logoPath, company.originCountry)
            }
        }
    }

    fun spokenLanguages(titleId: Long): List<TmdbSpokenLanguageRecord> {
        val links = sql.createQuery(TmdbTitleSpokenLanguage::class) {
            where(table.tmdbTitle.id eq titleId)
            orderBy(table.position.asc())
            select(table)
        }.execute()
        if (links.isEmpty()) return emptyList()
        val languages = sql.createQuery(TmdbSpokenLanguage::class) {
            where(table.id valueIn links.map { it.spokenLanguage.id }.distinct())
            select(table)
        }.execute().associateBy { it.id }
        return links.mapNotNull { link ->
            languages[link.spokenLanguage.id]?.let { language ->
                TmdbSpokenLanguageRecord(language.isoCode, language.name)
            }
        }
    }

    private fun saveCountries(titleId: Long, countries: List<TmdbCountryRecord>) {
        sql.createDelete(TmdbTitleCountry::class) {
            where(table.tmdbTitle.id eq titleId)
        }.execute()
        countries.forEachIndexed { index, country ->
            val existing = sql.createQuery(TmdbCountry::class) {
                where(table.isoCode eq country.isoCode)
                select(table)
            }.fetchOneOrNull()
            val stored = sql.saveOrInsert(
                existing,
                TmdbCountry {
                    existing?.let { id = it.id }
                    isoCode = country.isoCode
                    name = country.name
                },
            )
            sql.save(
                TmdbTitleCountry {
                    tmdbTitle { id = titleId }
                    this.country { id = stored.id }
                    position = index
                },
            )
        }
    }

    private fun saveCompanies(titleId: Long, companies: List<TmdbCompanyRecord>, now: Long) {
        sql.createDelete(TmdbTitleCompany::class) {
            where(table.tmdbTitle.id eq titleId)
        }.execute()
        companies.forEachIndexed { index, company ->
            val existing = sql.createQuery(TmdbCompany::class) {
                where(table.tmdbCompanyId eq company.companyId)
                select(table)
            }.fetchOneOrNull()
            val stored = sql.saveOrInsert(
                existing,
                TmdbCompany {
                    existing?.let { id = it.id }
                    tmdbCompanyId = company.companyId
                    name = company.name
                    logoPath = company.logoPath ?: existing?.logoPath
                    originCountry = company.originCountry ?: existing?.originCountry
                    createdAt = existing?.createdAt ?: now
                    updatedAt = now
                },
            )
            sql.save(
                TmdbTitleCompany {
                    tmdbTitle { id = titleId }
                    this.company { id = stored.id }
                    position = index
                },
            )
        }
    }

    private fun saveSpokenLanguages(titleId: Long, languages: List<TmdbSpokenLanguageRecord>) {
        sql.createDelete(TmdbTitleSpokenLanguage::class) {
            where(table.tmdbTitle.id eq titleId)
        }.execute()
        languages.forEachIndexed { index, language ->
            val existing = sql.createQuery(TmdbSpokenLanguage::class) {
                where(table.isoCode eq language.isoCode)
                select(table)
            }.fetchOneOrNull()
            val stored = sql.saveOrInsert(
                existing,
                TmdbSpokenLanguage {
                    existing?.let { id = it.id }
                    isoCode = language.isoCode
                    name = language.name
                },
            )
            sql.save(
                TmdbTitleSpokenLanguage {
                    tmdbTitle { id = titleId }
                    spokenLanguage { id = stored.id }
                    position = index
                },
            )
        }
    }
}
