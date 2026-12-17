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
 * Localized name and description of a [Title].
 *
 * One row per language, so the library keeps every language it has been shown in and
 * a language switch does not re-download the title. The pair ([titleRow], [language])
 * is the business key: saving the English text twice updates it in place.
 *
 * For a title born from a release, [name] is what the parser read out of the release
 * and [overview] stays empty until TMDB fills it.
 */
@Entity
@Table(name = "title_translation")
interface TitleText {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    @Key
    @ManyToOne
    @JoinColumn(name = "title_id")
    val titleRow: Title

    @Key
    val language: Language

    /** Localized title, as TMDB returned it or as it was parsed from a release. */
    val name: String

    /** Original title. */
    @Column(name = "original_title")
    val originalTitle: String?

    val overview: String?

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
