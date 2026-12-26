package ru.otklik.server.mail.infra

import org.jetbrains.exposed.v1.core.Table

object MailingListMembersTable : Table("mailing_list_members") {
    val mailingListId = long("mailing_list_id")
    val userId = long("user_id")

    override val primaryKey = PrimaryKey(mailingListId, userId)
}
