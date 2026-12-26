package ru.otklik.server.surveys.api

import ru.otklik.server.common.FieldError
import ru.otklik.server.common.validationFailed
import ru.otklik.server.surveys.service.AssignedSurvey
import ru.otklik.server.surveys.service.ChoiceAnswer
import ru.otklik.server.surveys.service.ChoiceStats
import ru.otklik.server.surveys.service.EnpsStats
import ru.otklik.server.surveys.service.ParticipationStats
import ru.otklik.server.surveys.service.Question
import ru.otklik.server.surveys.service.QuestionDraft
import ru.otklik.server.surveys.service.QuestionResult
import ru.otklik.server.surveys.service.ScaleStats
import ru.otklik.server.surveys.service.ScoreAnswer
import ru.otklik.server.surveys.service.SubmittedAnswer
import ru.otklik.server.surveys.service.Survey
import ru.otklik.server.surveys.service.SurveyDraft
import ru.otklik.server.surveys.service.SurveyForm
import ru.otklik.server.surveys.service.SurveyOverview
import ru.otklik.server.surveys.service.SurveyReport
import ru.otklik.server.surveys.service.SurveyResultsCalculator
import ru.otklik.server.surveys.service.SurveyResultsView
import ru.otklik.server.surveys.service.TextAnswer
import ru.otklik.server.surveys.service.TextStats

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
                dto.score != null -> ScoreAnswer(dto.score)
                dto.selectedOptions != null -> ChoiceAnswer(dto.selectedOptions)
                else -> TextAnswer(dto.text.orEmpty())
            }
            SubmittedAnswer(dto.questionId, value)
        }
    }
    if (errors.isNotEmpty()) throw validationFailed(errors)
    return answers
}

fun SubmittedAnswer.toDto(): AnswerDto = when (val v = value) {
    is ScoreAnswer -> AnswerDto(questionId, score = v.value)
    is ChoiceAnswer -> AnswerDto(questionId, selectedOptions = v.optionIndexes)
    is TextAnswer -> AnswerDto(questionId, text = v.value)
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
        is ScaleStats -> base.copy(
            average = s.average,
            distribution = s.distribution.map { ValueCountDto(it.value, it.count) },
        )
        is EnpsStats -> base.copy(
            enps = EnpsDto(s.score, s.promoters, s.passives, s.detractors),
            distribution = s.distribution.map { ValueCountDto(it.value, it.count) },
        )
        is ChoiceStats -> base.copy(
            options = s.options.map {
                OptionCountDto(it.option, it.count, it.percent)
            },
        )
        is TextStats -> base.copy(textAnswers = s.answers)
    }
}
