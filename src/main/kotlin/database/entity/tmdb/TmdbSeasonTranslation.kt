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

/** One language's name and overview of a [TmdbSeason]. */
@Entity
@Table(name = "tmdb_season_translation")
interface TmdbSeasonTranslation {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Season. */
    @Key
    @ManyToOne
    @JoinColumn(name = "season_id")
    val season: TmdbSeason

    /** Language. */
    @Key
    val language: Language

    /** Localized name. */
    val name: String

    /** Overview text. */
    val overview: String?

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
