package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.Table

object SurveyAnswersTable : Table("survey_answers") {
    val responseId = long("response_id")
    val questionId = long("question_id")
    val score = short("score").nullable()
    val selectedOptions = array<Short>("selected_options").nullable()
    val textValue = text("text_value").nullable()

    override val primaryKey = PrimaryKey(responseId, questionId)
}
