package ru.otklik.server.mail.infra

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

object MailingListsTable : Table("mailing_lists") {
    val id = long("id").autoIncrement()
    val address = varchar("address", 254)
    val title = varchar("title", 200)
    val createdAt = timestampWithTimeZone("created_at")

    override val primaryKey = PrimaryKey(id)
}
