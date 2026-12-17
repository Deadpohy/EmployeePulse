package ru.otklik.server.common

import org.jetbrains.exposed.v1.exceptions.ExposedSQLException
import java.sql.SQLException
import java.sql.SQLTransientConnectionException
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

fun Instant.toDbTime(): OffsetDateTime = atOffset(ZoneOffset.UTC)

fun Throwable.isDatabaseUnavailable(): Boolean = generateSequence(this) { it.cause }.filterIsInstance<SQLException>()
    .any { it is SQLTransientConnectionException || it.sqlState?.startsWith("08") == true }

const val PG_UNIQUE_VIOLATION = "23505"

inline fun <T> onUniqueViolation(constraint: String, error: () -> DomainException, block: () -> T): T = try {
    block()
} catch (e: ExposedSQLException) {
    val text = e.message.orEmpty() + " " + e.cause?.message.orEmpty()
    if (e.sqlState == PG_UNIQUE_VIOLATION && constraint in text) throw error() else throw e
}
