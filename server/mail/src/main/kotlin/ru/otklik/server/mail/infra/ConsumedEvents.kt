package ru.otklik.server.mail.infra

import org.jetbrains.exposed.v1.core.Table

internal object ConsumedEvents : Table("mail_consumed_events") {
    val eventId = long("event_id")
    override val primaryKey = PrimaryKey(eventId)
}
