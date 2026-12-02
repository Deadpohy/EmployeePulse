package ru.otklik.server.mail.infra

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import ru.otklik.server.mail.service.Folder
import ru.otklik.server.mail.service.MessageKind
import ru.otklik.server.mail.service.RecipientType

object MailingListsTable : Table("mailing_lists") {
    val id = long("id").autoIncrement()
    val address = varchar("address", 254)
    val title = varchar("title", 200)
    val createdAt = timestampWithTimeZone("created_at")

    override val primaryKey = PrimaryKey(id)
}

object MailingListMembersTable : Table("mailing_list_members") {
    val mailingListId = long("mailing_list_id")
    val userId = long("user_id")

    override val primaryKey = PrimaryKey(mailingListId, userId)
}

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

object MessageRecipientsTable : Table("message_recipients") {
    val messageId = long("message_id")
    val userId = long("user_id")
    val type = enumerationByName<RecipientType>("type", 8)
    val viaMailingListId = long("via_mailing_list_id").nullable()

    override val primaryKey = PrimaryKey(messageId, userId)
}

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
