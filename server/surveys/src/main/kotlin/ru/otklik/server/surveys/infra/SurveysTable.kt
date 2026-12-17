package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import ru.otklik.server.surveys.service.SurveyStatus

object SurveysTable : Table("surveys") {
    val id = long("id").autoIncrement()
    val authorId = long("author_id")
    val title = varchar("title", 300)
    val description = text("description")
    val isAnonymous = bool("is_anonymous")
    val status = enumerationByName<SurveyStatus>("status", 16)
    val durationDays = short("duration_days")
    val version = long("version")
    val createdAt = timestampWithTimeZone("created_at")
    val publishedAt = timestampWithTimeZone("published_at").nullable()
    val endsAt = timestampWithTimeZone("ends_at").nullable()
    val closedAt = timestampWithTimeZone("closed_at").nullable()

    override val primaryKey = PrimaryKey(id)
}
