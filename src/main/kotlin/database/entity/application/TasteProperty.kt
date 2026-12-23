package com.github.korurg.database.entity.application

import org.babyfish.jimmer.sql.Column
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.Table

/** A taste property measured by the survey; [code] is its stable identifier. */
@Entity
@Table(name = "taste_property")
interface TasteProperty {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Stable identifier. */
    @Key
    val code: String

    /** Russian name. */
    @Column(name = "name_ru")
    val nameRu: String

    /** English name. */
    @Column(name = "name_en")
    val nameEn: String

    /** Property kind. */
    val kind: TastePropertyKind
}
