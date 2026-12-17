package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

object SurveyReportsTable : Table("survey_reports") {
    val id = long("id").autoIncrement()
    val surveyId = long("survey_id")
    val authorId = long("author_id")
    val body = text("body")
    val publishedAt = timestampWithTimeZone("published_at")

    override val primaryKey = PrimaryKey(id)
}
