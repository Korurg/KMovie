package com.github.korurg.database

import com.github.korurg.database.entity.TmdbPopularCache
import com.github.korurg.database.entity.fetchedAt
import com.github.korurg.database.entity.id
import com.github.korurg.database.entity.language
import com.github.korurg.database.entity.media
import com.github.korurg.database.entity.payload
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.kt.KSqlClient
import org.babyfish.jimmer.sql.kt.ast.expression.eq

/**
 * The cached "popular" list of each media type and language.
 *
 * One row per (media, language): saving a list replaces the previous payload of that
 * language only and refreshes [TmdbPopularCache.fetchedAt], which is what the service
 * compares against the TTL.
 */
class TmdbPopularCacheRepository(private val sql: KSqlClient) {

    fun find(media: MediaType, language: Language): TmdbPopularCache? =
        sql.createQuery(TmdbPopularCache::class) {
            where(table.media eq media)
            where(table.language eq language)
            select(table)
        }.fetchOneOrNull()

    fun save(media: MediaType, language: Language, payload: String, fetchedAt: Long): TmdbPopularCache {
        val draft = TmdbPopularCache {
            this.media = media
            this.language = language
            this.payload = payload
            this.fetchedAt = fetchedAt
        }
        return sql.save(draft).modifiedEntity
    }

    /** Drops every language of [media]; a language change is not a cache event. */
    fun clearAll(media: MediaType) {
        sql.createDelete(TmdbPopularCache::class) {
            where(table.media eq media)
        }.execute()
    }
}
