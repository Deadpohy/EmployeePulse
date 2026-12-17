package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.Table

object SurveyAudienceTable : Table("survey_audience") {
    val surveyId = long("survey_id")
    val departmentId = long("department_id")

    override val primaryKey = PrimaryKey(surveyId, departmentId)
}
