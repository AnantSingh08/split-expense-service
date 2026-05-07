package com.splitEz.db

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.jetbrains.exposed.sql.Transaction
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import org.jetbrains.exposed.sql.transactions.transaction

/**
 * Runs [block] inside a blocking Exposed transaction on the app [Database][org.jetbrains.exposed.sql.Database].
 */
fun <T> dbTransaction(block: Transaction.() -> T): T =
    transaction(DatabaseFactory.requireDatabase(), statement = block)

/**
 * Runs [block] inside a coroutine-friendly Exposed transaction (uses JDBC on [dispatcher], default IO).
 */
suspend fun <T> dbSuspendTransaction(
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    block: suspend Transaction.() -> T,
): T =
    newSuspendedTransaction(
        context = dispatcher,
        db = DatabaseFactory.requireDatabase(),
        statement = block,
    )
