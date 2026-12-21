package com.github.korurg.database.entity.tmdb

import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/** One crew member of a [TmdbTitle], with the job and department TMDB reports. */
@Entity
@Table(name = "tmdb_title_crew")
interface TmdbTitleCrew {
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

    /** Job. */
    @Key
    val job: String

    /** Department. */
    @Key
    val department: String
}
