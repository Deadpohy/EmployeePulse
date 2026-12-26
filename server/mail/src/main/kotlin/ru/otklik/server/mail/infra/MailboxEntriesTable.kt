package ru.otklik.server.mail.infra

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import ru.otklik.server.mail.service.Folder

object MailboxEntriesTable : Table("mailbox_entries") {
    val id = long("id").autoIncrement()
    val ownerId = long("owner_id")
    val messageId = long("message_id")
    val folder = enumerationByName<Folder>("folder", 16)
    val isRead = bool("is_read")
    val isStarred = bool("is_starred")
    val trashedAt = timestampWithTimeZone("trashed_at").nullable()
    val createdAt = timestampWithTimeZone("created_at")

    override val primaryKey = PrimaryKey(id)
}
