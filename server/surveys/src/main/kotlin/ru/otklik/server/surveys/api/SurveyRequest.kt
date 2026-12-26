package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable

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
