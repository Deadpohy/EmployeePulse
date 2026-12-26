package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable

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
