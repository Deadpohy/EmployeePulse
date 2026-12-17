package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable
import ru.otklik.server.surveys.service.SurveyStatus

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
