package com.github.korurg.database.entity.application

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Table

/** Raw score and answer count of a property; normalized preference is computed on read. */
@Entity
@Table(name = "taste_preference")
interface TastePreference {
    /** Property identifier. */
    @Id
    @Column(name = "property_id")
    val propertyId: Long

    /** Raw score sum. */
    val score: Int

    /** Number of selected statements affecting the property. */
    @Column(name = "answers_count")
    val answersCount: Int

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
