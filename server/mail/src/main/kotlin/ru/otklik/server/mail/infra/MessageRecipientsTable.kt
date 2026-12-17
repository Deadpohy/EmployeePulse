package ru.otklik.server.mail.infra

import org.jetbrains.exposed.v1.core.Table
import ru.otklik.server.mail.service.RecipientType

object MessageRecipientsTable : Table("message_recipients") {
    val messageId = long("message_id")
    val userId = long("user_id")
    val type = enumerationByName<RecipientType>("type", 8)
    val viaMailingListId = long("via_mailing_list_id").nullable()

    override val primaryKey = PrimaryKey(messageId, userId)
}
