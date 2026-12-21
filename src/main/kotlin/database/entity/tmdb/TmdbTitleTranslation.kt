package com.github.korurg.database.entity.tmdb

import com.github.korurg.shared.language.Language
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
 * Localized text of a [TmdbTitle]: one row per language.
 *
 * TMDB returns names, overviews and taglines in the requested language, so saving a
 * second language adds a row instead of overwriting the first.
 */
@Entity
@Table(name = "tmdb_title_translation")
interface TmdbTitleTranslation {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** TMDB title. */
    @Key
    @ManyToOne
    @JoinColumn(name = "tmdb_title_id")
    val tmdbTitle: TmdbTitle

    /** Language. */
    @Key
    val language: Language

    /** Localized title. */
    val title: String

    /** Original title. */
    @Column(name = "original_title")
    val originalTitle: String?

    /** Overview text. */
    val overview: String?

    /** Tagline. */
    val tagline: String?

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
