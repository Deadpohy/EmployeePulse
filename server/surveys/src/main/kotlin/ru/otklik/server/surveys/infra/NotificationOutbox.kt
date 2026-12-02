package ru.otklik.server.surveys.infra

import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import ru.otklik.server.common.MailNotification
import ru.otklik.server.common.NotificationSink
import ru.otklik.server.common.TransactionRunner

private object Outbox : Table("survey_mail_outbox") {
    val id = long("id").autoIncrement()
    val payload = text("payload")
    override val primaryKey = PrimaryKey(id)
}

class NotificationOutbox(private val tx: TransactionRunner) : NotificationSink {
    override fun send(recipientIds: Collection<Long>, subject: String, body: String, actionLink: String) {
        recipientIds.distinct().chunked(500).forEach { recipients ->
            Outbox.insert {
                it[payload] = Json.encodeToString(MailNotification(recipients, subject, body, actionLink))
            }
        }
    }

    fun publishNext(publish: (Long, String) -> Unit): Boolean = tx.inTransaction {
        val row = Outbox.selectAll().orderBy(Outbox.id, SortOrder.ASC).limit(1).forUpdate()
            .firstOrNull() ?: return@inTransaction false
        val id = row[Outbox.id]
        publish(id, row[Outbox.payload])
        Outbox.deleteWhere { Outbox.id eq id }
        true
    }
}
