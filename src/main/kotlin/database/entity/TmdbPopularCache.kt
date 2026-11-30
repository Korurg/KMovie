package com.github.korurg.database.entity

import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/**
 * The "popular" list of one media type, cached in the database.
 *
 * TMDB's popular lists change slowly and are shown on every home screen visit, so
 * they are fetched at most once per [MEDIA_TTL_MILLIS] and served from here in
 * between. [payload] is the serialized list of application models, so the cache does
 * not depend on the wire format.
 *
 * The list is localized: TMDB returns titles in the requested language, so a row is
 * keyed by [media] *and* [language]. Switching the app language must not hand back the
 * other language's titles for three days.
 */
@Entity
@Table(name = "tmdb_popular_cache")
interface TmdbPopularCache {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    @Key
    val media: MediaType

    @Key
    val language: Language

    /** Serialized `List<TmdbTitle>` in [language]. */
    val payload: String

    @Column(name = "fetched_at")
    val fetchedAt: Long

    companion object {
        /** The list is refreshed every three days, as required for the home screen. */
        const val MEDIA_TTL_MILLIS: Long = 3L * 24 * 60 * 60 * 1000
    }
}
