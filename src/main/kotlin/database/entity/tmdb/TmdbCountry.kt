package com.github.korurg.database.entity.tmdb

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/** A production country returned by TMDB, shared by every title. */
@Entity
@Table(name = "tmdb_country")
interface TmdbCountry {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** ISO 3166-1 country code. */
    @Key
    @Column(name = "iso_code")
    val isoCode: String

    /** Name. */
    val name: String
}
