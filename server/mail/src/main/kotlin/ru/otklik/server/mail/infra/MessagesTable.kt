package ru.otklik.server.mail.infra

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import ru.otklik.server.mail.service.MessageKind

object MessagesTable : Table("messages") {
    val id = long("id").autoIncrement()
    val kind = enumerationByName<MessageKind>("kind", 16)
    val senderId = long("sender_id").nullable()
    val subject = varchar("subject", 500)
    val body = text("body")
    val threadId = long("thread_id").nullable()
    val replyToId = long("reply_to_id").nullable()
    val actionLink = varchar("action_link", 500).nullable()
    val createdAt = timestampWithTimeZone("created_at")
    val sentAt = timestampWithTimeZone("sent_at")

    override val primaryKey = PrimaryKey(id)
}
