package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable
import ru.otklik.server.common.FieldError
import ru.otklik.server.common.validationFailed
import ru.otklik.server.surveys.service.AnswerValue
import ru.otklik.server.surveys.service.AssignedSurvey
import ru.otklik.server.surveys.service.ParticipationStats
import ru.otklik.server.surveys.service.Question
import ru.otklik.server.surveys.service.QuestionDraft
import ru.otklik.server.surveys.service.QuestionResult
import ru.otklik.server.surveys.service.QuestionStats
import ru.otklik.server.surveys.service.QuestionType
import ru.otklik.server.surveys.service.SubmitOutcome
import ru.otklik.server.surveys.service.SubmittedAnswer
import ru.otklik.server.surveys.service.Survey
import ru.otklik.server.surveys.service.SurveyDraft
import ru.otklik.server.surveys.service.SurveyForm
import ru.otklik.server.surveys.service.SurveyOverview
import ru.otklik.server.surveys.service.SurveyReport
import ru.otklik.server.surveys.service.SurveyResultsCalculator
import ru.otklik.server.surveys.service.SurveyResultsView
import ru.otklik.server.surveys.service.SurveyStatus

@Serializable
data class QuestionRequest(
    val type: QuestionType,
    val text: String,
    val required: Boolean = true,
    val options: List<String> = emptyList(),
)

@Serializable
data class SurveyRequest(
    val title: String,
    val description: String = "",
    val isAnonymous: Boolean,
    val durationDays: Int = 7,
    val audienceDepartmentIds: List<Long> = emptyList(),
    val questions: List<QuestionRequest> = emptyList(),
    val version: Long? = null,
)

@Serializable
data class AnswerDto(
    val questionId: Long,
    val score: Int? = null,
    val selectedOptions: List<Int>? = null,
    val text: String? = null,
)

@Serializable
data class SubmitResponseRequest(val answers: List<AnswerDto>)

@Serializable
data class PublishReportRequest(val body: String)

@Serializable
data class QuestionDto(
    val id: Long,
    val position: Int,
    val type: QuestionType,
    val text: String,
    val required: Boolean,
    val options: List<String>,
)

@Serializable
data class ParticipationDto(val invited: Long, val responded: Long, val responseRate: Double)

@Serializable
data class ReportDto(val authorId: Long, val body: String, val publishedAt: String)

@Serializable
data class SurveyDto(
    val id: Long,
    val authorId: Long,
    val title: String,
    val description: String,
    val isAnonymous: Boolean,
    val status: SurveyStatus,
    val durationDays: Int,
    val audienceDepartmentIds: List<Long>,
    val version: Long,
    val createdAt: String,
    val publishedAt: String?,
    val endsAt: String?,
    val closedAt: String?,
    val questions: List<QuestionDto>,
    val participation: ParticipationDto?,
    val report: ReportDto?,
)

@Serializable
data class SurveySummaryDto(
    val id: Long,
    val title: String,
    val status: SurveyStatus,
    val isAnonymous: Boolean,
    val audienceDepartmentIds: List<Long>,
    val createdAt: String,
    val publishedAt: String?,
    val endsAt: String?,
)

@Serializable
data class AssignedSurveyDto(
    val id: Long,
    val title: String,
    val status: SurveyStatus,
    val isAnonymous: Boolean,
    val endsAt: String?,
    val hasResponded: Boolean,
)

@Serializable
data class SurveyFormDto(
    val id: Long,
    val title: String,
    val description: String,
    val isAnonymous: Boolean,
    val status: SurveyStatus,
    val endsAt: String?,
    val hasResponded: Boolean,
    val canEditResponse: Boolean,
    val questions: List<QuestionDto>,
    val myAnswers: List<AnswerDto>?,
)

@Serializable
data class SubmitResponseResult(val status: SubmitOutcome)

@Serializable
data class ValueCountDto(val value: Int, val count: Int)

@Serializable
data class OptionCountDto(val option: String, val count: Int, val percent: Double)

@Serializable
data class EnpsDto(val score: Int, val promoters: Int, val passives: Int, val detractors: Int)

@Serializable
data class QuestionResultDto(
    val questionId: Long,
    val position: Int,
    val type: QuestionType,
    val text: String,
    val suppressed: Boolean,
    val answeredCount: Int?,
    val average: Double? = null,
    val enps: EnpsDto? = null,
    val distribution: List<ValueCountDto>? = null,
    val options: List<OptionCountDto>? = null,
    val textAnswers: List<String>? = null,
)

@Serializable
data class SurveyResultsDto(
    val surveyId: Long,
    val title: String,
    val isAnonymous: Boolean,
    val minGroupSize: Int,
    val departmentIds: List<Long>?,
    val participation: ParticipationDto?,
    val suppressed: Boolean,
    val responseCount: Int?,
    val questions: List<QuestionResultDto>,
)

fun SurveyRequest.toDraft() = SurveyDraft(
    title = title,
    description = description,
    isAnonymous = isAnonymous,
    durationDays = durationDays,
    audienceDepartmentIds = audienceDepartmentIds.toSet(),
    questions = questions.map { QuestionDraft(it.type, it.text, it.required, it.options) },
)

fun List<AnswerDto>.toSubmittedAnswers(): List<SubmittedAnswer> {
    val errors = mutableListOf<FieldError>()
    val answers = mapIndexedNotNull { index, dto ->
        val provided = listOfNotNull(dto.score, dto.selectedOptions, dto.text).size
        if (provided != 1) {
            errors += FieldError("answers[$index]", "Укажите ровно одно из полей: score, selectedOptions, text")
            null
        } else {
            val value = when {
                dto.score != null -> AnswerValue.Score(dto.score)
                dto.selectedOptions != null -> AnswerValue.Choice(dto.selectedOptions)
                else -> AnswerValue.Text(dto.text.orEmpty())
            }
            SubmittedAnswer(dto.questionId, value)
        }
    }
    if (errors.isNotEmpty()) throw validationFailed(errors)
    return answers
}

fun SubmittedAnswer.toDto(): AnswerDto = when (val v = value) {
    is AnswerValue.Score -> AnswerDto(questionId, score = v.value)
    is AnswerValue.Choice -> AnswerDto(questionId, selectedOptions = v.optionIndexes)
    is AnswerValue.Text -> AnswerDto(questionId, text = v.value)
}

fun Question.toDto() = QuestionDto(id, position, type, text, required, options)

fun ParticipationStats.toDto() = ParticipationDto(invited, responded, Math.round(rate * 1000) / 1000.0)

fun SurveyReport.toDto() = ReportDto(authorId, body, publishedAt.toString())

fun SurveyOverview.toDto() = SurveyDto(
    id = survey.id,
    authorId = survey.authorId,
    title = survey.title,
    description = survey.description,
    isAnonymous = survey.isAnonymous,
    status = survey.status,
    durationDays = survey.durationDays,
    audienceDepartmentIds = survey.audienceDepartmentIds.sorted(),
    version = survey.version,
    createdAt = survey.createdAt.toString(),
    publishedAt = survey.publishedAt?.toString(),
    endsAt = survey.endsAt?.toString(),
    closedAt = survey.closedAt?.toString(),
    questions = survey.questions.map { it.toDto() },
    participation = participation?.toDto(),
    report = report?.toDto(),
)

fun Survey.toSummaryDto() = SurveySummaryDto(
    id = id,
    title = title,
    status = status,
    isAnonymous = isAnonymous,
    audienceDepartmentIds = audienceDepartmentIds.sorted(),
    createdAt = createdAt.toString(),
    publishedAt = publishedAt?.toString(),
    endsAt = endsAt?.toString(),
)

fun AssignedSurvey.toDto() = AssignedSurveyDto(
    id = survey.id,
    title = survey.title,
    status = survey.status,
    isAnonymous = survey.isAnonymous,
    endsAt = survey.endsAt?.toString(),
    hasResponded = hasResponded,
)

fun SurveyForm.toDto() = SurveyFormDto(
    id = survey.id,
    title = survey.title,
    description = survey.description,
    isAnonymous = survey.isAnonymous,
    status = survey.status,
    endsAt = survey.endsAt?.toString(),
    hasResponded = hasResponded,
    canEditResponse = canEditResponse,
    questions = survey.questions.map { it.toDto() },
    myAnswers = myAnswers?.map { it.toDto() },
)

fun SurveyResultsView.toDto() = SurveyResultsDto(
    surveyId = survey.id,
    title = survey.title,
    isAnonymous = survey.isAnonymous,
    minGroupSize = SurveyResultsCalculator.MIN_GROUP_SIZE,
    departmentIds = scope.departmentIds?.sorted(),
    participation = participation?.toDto(),
    suppressed = results.suppressed,
    responseCount = results.responseCount,
    questions = results.questions.map { it.toDto() },
)

fun QuestionResult.toDto(): QuestionResultDto {
    val base = QuestionResultDto(
        questionId = question.id,
        position = question.position,
        type = question.type,
        text = question.text,
        suppressed = suppressed,
        answeredCount = answeredCount,
    )
    return when (val s = stats) {
        null -> base
        is QuestionStats.Scale -> base.copy(
            average = s.average,
            distribution = s.distribution.map { ValueCountDto(it.value, it.count) },
        )
        is QuestionStats.Enps -> base.copy(
            enps = EnpsDto(s.score, s.promoters, s.passives, s.detractors),
            distribution = s.distribution.map { ValueCountDto(it.value, it.count) },
        )
        is QuestionStats.Choice -> base.copy(
            options = s.options.map {
                OptionCountDto(it.option, it.count, it.percent)
            },
        )
        is QuestionStats.Text -> base.copy(textAnswers = s.answers)
    }
}
