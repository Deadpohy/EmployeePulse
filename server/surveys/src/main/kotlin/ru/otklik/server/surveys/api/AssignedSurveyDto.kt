package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable
import ru.otklik.server.surveys.service.SurveyStatus

@Serializable
data class AssignedSurveyDto(
    val id: Long,
    val title: String,
    val status: SurveyStatus,
    val isAnonymous: Boolean,
    val endsAt: String?,
    val hasResponded: Boolean,
)
