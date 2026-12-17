package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.date

object SurveyResponsesTable : Table("survey_responses") {
    val id = long("id").autoIncrement()
    val surveyId = long("survey_id")
    val respondentId = long("respondent_id").nullable()
    val departmentId = long("department_id").nullable()
    val submittedOn = date("submitted_on")

    override val primaryKey = PrimaryKey(id)
}
