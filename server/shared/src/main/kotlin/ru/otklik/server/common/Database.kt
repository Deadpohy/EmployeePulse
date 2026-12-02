package ru.otklik.server.common

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.core.DatabaseConfig
import org.jetbrains.exposed.v1.exceptions.ExposedSQLException
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory
import java.sql.Connection
import java.sql.SQLException
import java.sql.SQLTransientConnectionException
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

class DatabaseHandle(val dataSource: HikariDataSource, val database: Database) : AutoCloseable {
    override fun close() = dataSource.close()
}

object DatabaseFactory {
    private val log = LoggerFactory.getLogger(DatabaseFactory::class.java)

    fun connect(settings: DatabaseSettings): DatabaseHandle {
        val dataSource = HikariDataSource(
            HikariConfig().apply {
                jdbcUrl = settings.url
                username = settings.user
                password = settings.password
                connectionTimeout = 3_000
                addDataSourceProperty("connectTimeout", "3")
                addDataSourceProperty("socketTimeout", "15")
                maximumPoolSize = settings.maxPoolSize
                poolName = "otklik-db"
                transactionIsolation = "TRANSACTION_READ_COMMITTED"
            },
        )

        try {
            Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate()
        } catch (e: Exception) {
            dataSource.close()
            throw e
        }
        log.info("Подключение к БД установлено, миграции применены: {}", settings.url)

        val database = Database.connect(
            datasource = dataSource,
            databaseConfig = DatabaseConfig {
                defaultIsolationLevel = Connection.TRANSACTION_READ_COMMITTED
                defaultMaxAttempts = 1
            },
        )
        return DatabaseHandle(dataSource, database)
    }
}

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

class ExposedTransactionRunner(private val database: Database) : TransactionRunner {
    override fun <T> inTransaction(block: () -> T): T = transaction(database) { block() }
}
