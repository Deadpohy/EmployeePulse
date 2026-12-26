package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.Table

internal object Outbox : Table("survey_mail_outbox") {
    val id = long("id").autoIncrement()
    val payload = text("payload")
    override val primaryKey = PrimaryKey(id)
}
