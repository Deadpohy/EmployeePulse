package ru.otklik.server.common

import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.v1.jdbc.Database

class DatabaseHandle(val dataSource: HikariDataSource, val database: Database) : AutoCloseable {
    override fun close() = dataSource.close()
}
