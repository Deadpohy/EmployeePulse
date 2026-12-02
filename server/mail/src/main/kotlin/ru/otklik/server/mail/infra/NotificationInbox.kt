package ru.otklik.server.mail.infra

import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import ru.otklik.server.common.MailNotification
import ru.otklik.server.common.TransactionRunner
import ru.otklik.server.mail.service.SystemMailer

private object ConsumedEvents : Table("mail_consumed_events") {
    val eventId = long("event_id")
    override val primaryKey = PrimaryKey(eventId)
}

class NotificationInbox(private val tx: TransactionRunner, private val mailer: SystemMailer) {
    fun deliver(eventId: Long, payload: String) = tx.inTransaction {
        if (ConsumedEvents.insertIgnore { it[ConsumedEvents.eventId] = eventId }.insertedCount == 1) {
            val event = Json.decodeFromString<MailNotification>(payload)
            mailer.send(event.recipientIds, event.subject, event.body, event.actionLink)
        }
    }
}
