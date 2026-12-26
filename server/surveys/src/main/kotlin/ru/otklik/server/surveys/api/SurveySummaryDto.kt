package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable
import ru.otklik.server.surveys.service.SurveyStatus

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
