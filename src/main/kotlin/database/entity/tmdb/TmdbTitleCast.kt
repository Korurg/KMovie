package com.github.korurg.database.entity.tmdb

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/** One actor of a [TmdbTitle]'s cast, in the order TMDB lists them. */
@Entity
@Table(name = "tmdb_title_cast")
interface TmdbTitleCast {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** TMDB title. */
    @Key
    @ManyToOne
    @JoinColumn(name = "tmdb_title_id")
    val tmdbTitle: TmdbTitle

    /** Person. */
    @Key
    @ManyToOne
    @JoinColumn(name = "person_id")
    val person: TmdbPerson

    /** Character played, when known. */
    val character: String?

    /** TMDB billing order. */
    @Key
    @Column(name = "cast_order")
    val castOrder: Int
}
