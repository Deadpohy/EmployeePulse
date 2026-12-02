package ru.otklik.server.support

import org.testcontainers.DockerClientFactory
import org.testcontainers.postgresql.PostgreSQLContainer
import ru.otklik.server.common.DatabaseFactory
import ru.otklik.server.common.DatabaseSettings
import java.sql.DriverManager

object TestDatabase {
    val dockerAvailable: Boolean by lazy {
        runCatching { DockerClientFactory.instance().isDockerAvailable }.getOrDefault(false)
    }

    private val container: PostgreSQLContainer by lazy {
        PostgreSQLContainer("postgres:17").apply { start() }.also { started ->
            DatabaseFactory.connect(settingsOf(started)).close()
        }
    }

    private val tables = listOf(
        "survey_mail_outbox", "mail_consumed_events",
        "survey_reports", "survey_answers", "survey_responses", "survey_participants", "survey_questions",
        "survey_audience", "surveys", "mailbox_entries", "message_recipients", "messages",
        "mailing_list_members", "mailing_lists", "users", "departments",
    )

    fun settings(): DatabaseSettings = settingsOf(container)

    fun reset() {
        execute("TRUNCATE TABLE ${tables.joinToString()} RESTART IDENTITY CASCADE")
    }

    fun queryLong(sql: String, vararg params: Any): Long =
        DriverManager.getConnection(container.jdbcUrl, container.username, container.password).use { connection ->
            connection.prepareStatement(sql).use { statement ->
                params.forEachIndexed { index, value -> statement.setObject(index + 1, value) }
                statement.executeQuery().use { result ->
                    result.next()
                    result.getLong(1)
                }
            }
        }

    private fun execute(sql: String) {
        DriverManager.getConnection(container.jdbcUrl, container.username, container.password).use { connection ->
            connection.createStatement().use { it.execute(sql) }
        }
    }

    private fun settingsOf(container: PostgreSQLContainer) =
        DatabaseSettings(container.jdbcUrl, container.username, container.password, maxPoolSize = 10)
}
