package com.github.korurg.database.entity.application

import com.github.korurg.shared.status.TitleStatus
import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Table

/**
 * Collection status and favourite mark of a title.
 *
 * One row per title when either the status is set or the title is favourite; a row
 * with neither value is removed, so `title_status` holds only marked titles.
 */
@Entity
@Table(name = "title_status")
interface TitleStatusEntity {
    /** Title identifier. */
    @Id
    @Column(name = "title_id")
    val titleId: Long

    /** Section the title belongs to; `null` when only the favourite mark is set. */
    val status: TitleStatus?

    /** Whether the title is marked as favourite. */
    val favorite: Boolean

    /** Updated at. */
    @Column(name = "updated_at")
    val updatedAt: Long
}
