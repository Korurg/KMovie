package com.github.korurg.database.entity.tmdb

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/**
 * A TMDB person, shared by every title they acted in or worked on.
 *
 * The person row is deduplicated by the TMDB person id; [TmdbTitleCast] and
 * [TmdbTitleCrew] point to it, so the same actor or director is stored once.
 */
@Entity
@Table(name = "tmdb_person")
interface TmdbPerson {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** TMDB person identifier. */
    @Key
    @Column(name = "tmdb_person_id")
    val tmdbPersonId: Long

    /** Name. */
    val name: String

    /** TMDB profile path. */
    @Column(name = "profile_path")
    val profilePath: String?

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
