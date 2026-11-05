package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.date
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import ru.otklik.server.surveys.service.QuestionType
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

object SurveyAudienceTable : Table("survey_audience") {
    val surveyId = long("survey_id")
    val departmentId = long("department_id")

    override val primaryKey = PrimaryKey(surveyId, departmentId)
}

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

object SurveyParticipantsTable : Table("survey_participants") {
    val surveyId = long("survey_id")
    val userId = long("user_id")
    val hasResponded = bool("has_responded")
    val remindedAt = timestampWithTimeZone("reminded_at").nullable()

    override val primaryKey = PrimaryKey(surveyId, userId)
}

object SurveyResponsesTable : Table("survey_responses") {
    val id = long("id").autoIncrement()
    val surveyId = long("survey_id")
    val respondentId = long("respondent_id").nullable()
    val departmentId = long("department_id").nullable()
    val submittedOn = date("submitted_on")

    override val primaryKey = PrimaryKey(id)
}

object SurveyAnswersTable : Table("survey_answers") {
    val responseId = long("response_id")
    val questionId = long("question_id")
    val score = short("score").nullable()
    val selectedOptions = array<Short>("selected_options").nullable()
    val textValue = text("text_value").nullable()

    override val primaryKey = PrimaryKey(responseId, questionId)
}

object SurveyReportsTable : Table("survey_reports") {
    val id = long("id").autoIncrement()
    val surveyId = long("survey_id")
    val authorId = long("author_id")
    val body = text("body")
    val publishedAt = timestampWithTimeZone("published_at")

    override val primaryKey = PrimaryKey(id)
}
