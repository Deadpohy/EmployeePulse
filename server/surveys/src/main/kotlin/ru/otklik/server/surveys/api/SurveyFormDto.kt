package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable
import ru.otklik.server.surveys.service.SurveyStatus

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
