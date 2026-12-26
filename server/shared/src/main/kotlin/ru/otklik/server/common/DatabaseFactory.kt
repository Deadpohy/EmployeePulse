package ru.otklik.server.common

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.core.DatabaseConfig
import org.jetbrains.exposed.v1.jdbc.Database
import org.slf4j.LoggerFactory
import java.sql.Connection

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
