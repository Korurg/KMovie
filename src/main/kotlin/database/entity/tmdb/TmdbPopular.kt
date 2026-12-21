package com.github.korurg.database.entity.tmdb

import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType
import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/**
 * One title of a TMDB "popular" list, keyed by media type and language.
 *
 * The list is not copied into a payload: each row points at its [TmdbTitle], so the
 * localized text, genres and details of a popular title are shared with the rest of
 * the TMDB domain. Refreshing a list replaces only its rows; titles that dropped out
 * of the list stay in `tmdb_title` for the library and continue watching.
 */
@Entity
@Table(name = "tmdb_popular")
interface TmdbPopular {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** TMDB title. */
    @Key
    @ManyToOne
    @JoinColumn(name = "tmdb_title_id")
    val tmdbTitle: TmdbTitle

    /** Media type of the list. */
    @Key
    val media: MediaType

    /** Language of the list. */
    @Key
    val language: Language

    /** Zero-based position in the list. */
    val position: Int

    /** When the list was fetched. */
    @Column(name = "fetched_at")
    val fetchedAt: Long
}
