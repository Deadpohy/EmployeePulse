package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class SurveyDraft(
    val title: String,
    val description: String,
    val durationDays: Int,
    val isAnonymous: Boolean,
    val audienceDepartmentIds: List<Long>,
    val questions: List<Question>,
    val version: Long?,
)
