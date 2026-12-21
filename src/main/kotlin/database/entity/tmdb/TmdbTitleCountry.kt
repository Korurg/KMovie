package com.github.korurg.database.entity.tmdb

import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/** Link between a [TmdbTitle] and its production [TmdbCountry], in response order. */
@Entity
@Table(name = "tmdb_title_country")
interface TmdbTitleCountry {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** TMDB title. */
    @Key
    @ManyToOne
    @JoinColumn(name = "tmdb_title_id")
    val tmdbTitle: TmdbTitle

    /** Country. */
    @Key
    @ManyToOne
    @JoinColumn(name = "country_id")
    val country: TmdbCountry

    /** Position in the response. */
    val position: Int
}
