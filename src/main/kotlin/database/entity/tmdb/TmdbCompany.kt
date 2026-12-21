package com.github.korurg.database.entity.tmdb

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/** A production company returned by TMDB, shared by every title it made. */
@Entity
@Table(name = "tmdb_company")
interface TmdbCompany {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** TMDB company identifier. */
    @Key
    @Column(name = "tmdb_company_id")
    val tmdbCompanyId: Long

    /** Name. */
    val name: String

    /** TMDB logo path. */
    @Column(name = "logo_path")
    val logoPath: String?

    /** Origin country code. */
    @Column(name = "origin_country")
    val originCountry: String?

    /** Created at. */
    @Column(name = "created_at")
    val createdAt: Long

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
