package com.github.korurg.database.entity.tmdb

import com.github.korurg.shared.language.Language
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/** One language's name of a [TmdbGenre]. */
@Entity
@Table(name = "tmdb_genre_translation")
interface TmdbGenreTranslation {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Genre. */
    @Key
    @ManyToOne
    @JoinColumn(name = "genre_id")
    val genre: TmdbGenre

    /** Language. */
    @Key
    val language: Language

    /** Name. */
    val name: String
}
