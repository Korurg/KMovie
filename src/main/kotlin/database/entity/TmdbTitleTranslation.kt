package com.github.korurg.database.entity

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
 * Localized name and description of a [TmdbTitle].
 *
 * One row per language, so the library keeps every language it has been shown in and
 * a language switch does not re-download the title. The pair ([tmdbTitle], [language])
 * is the business key: saving the English text twice updates it in place.
 */
@Entity
@Table(name = "tmdb_title_translation")
interface TmdbTitleTranslation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    @Key
    @ManyToOne
    @JoinColumn(name = "tmdb_title_id")
    val tmdbTitle: TmdbTitle

    @Key
    val language: Language

    /** Localized title as TMDB returned it for this language. */
    val title: String

    @Column(name = "original_title")
    val originalTitle: String?

    val overview: String?

    @Column(name = "updated_at")
    val updatedAt: Long
}
