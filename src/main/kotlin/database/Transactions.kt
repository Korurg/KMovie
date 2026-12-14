package com.github.korurg.database

import org.babyfish.jimmer.sql.kt.KSqlClient

/**
 * Runs [block] in one transaction.
 *
 * Several repository methods are read-modify-write pairs: they read the current row
 * and save a rebuilt copy, so two writers that read the same version overwrite each
 * other even with a single database connection. A transaction makes the whole pair
 * atomic; the caller decides where the boundary is, because only it knows which
 * operations belong to one user action.
 */
fun <T> KSqlClient.inTransaction(block: () -> T): T = transaction { block() }
