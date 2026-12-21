package com.github.korurg.database.entity.tmdb

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/** A spoken language returned by TMDB, shared by every title. */
@Entity
@Table(name = "tmdb_spoken_language")
interface TmdbSpokenLanguage {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** ISO 639-1 language code. */
    @Key
    @Column(name = "iso_code")
    val isoCode: String

    /** Name. */
    val name: String
}
