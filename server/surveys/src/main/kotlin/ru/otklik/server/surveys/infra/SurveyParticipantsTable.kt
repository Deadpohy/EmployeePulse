package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

object SurveyParticipantsTable : Table("survey_participants") {
    val surveyId = long("survey_id")
    val userId = long("user_id")
    val hasResponded = bool("has_responded")
    val remindedAt = timestampWithTimeZone("reminded_at").nullable()

    override val primaryKey = PrimaryKey(surveyId, userId)
}
