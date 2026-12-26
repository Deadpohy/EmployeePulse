package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.Table
import ru.otklik.server.surveys.service.QuestionType

object SurveyQuestionsTable : Table("survey_questions") {
    val id = long("id").autoIncrement()
    val surveyId = long("survey_id")
    val position = short("position")
    val type = enumerationByName<QuestionType>("type", 16)
    val questionText = varchar("text", 1_000)
    val isRequired = bool("is_required")
    val answerOptions = array<String>("options").nullable()

    override val primaryKey = PrimaryKey(id)
}
