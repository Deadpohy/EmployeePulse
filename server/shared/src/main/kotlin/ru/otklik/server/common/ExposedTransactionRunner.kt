package ru.otklik.server.common

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class ExposedTransactionRunner(private val database: Database) : TransactionRunner {
    override fun <T> inTransaction(block: () -> T): T = transaction(database) { block() }
}
