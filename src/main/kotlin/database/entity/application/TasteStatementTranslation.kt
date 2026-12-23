package com.github.korurg.database.entity.application

import com.github.korurg.shared.language.Language
import org.babyfish.jimmer.sql.Entity
import org.babyfish.jimmer.sql.GeneratedValue
import org.babyfish.jimmer.sql.GenerationType
import org.babyfish.jimmer.sql.Id
import org.babyfish.jimmer.sql.JoinColumn
import org.babyfish.jimmer.sql.Key
import org.babyfish.jimmer.sql.ManyToOne
import org.babyfish.jimmer.sql.Table

/** One language's wording of a [TasteStatement]. */
@Entity
@Table(name = "taste_statement_translation")
interface TasteStatementTranslation {
    /** Identifier. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long

    /** Statement. */
    @Key
    @ManyToOne
    @JoinColumn(name = "statement_id")
    val statement: TasteStatement

    /** Language. */
    @Key
    val language: Language

    /** Wording. */
    val text: String
}
