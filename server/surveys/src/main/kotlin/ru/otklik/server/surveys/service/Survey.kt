package ru.otklik.server.surveys.service

import java.time.Instant

data class Survey(
    val id: Long,
    val authorId: Long,
    val title: String,
    val description: String,
    val isAnonymous: Boolean,
    val status: SurveyStatus,
    val durationDays: Int,
    val audienceDepartmentIds: Set<Long>,
    val version: Long,
    val createdAt: Instant,
    val publishedAt: Instant?,
    val endsAt: Instant?,
    val closedAt: Instant?,
    val questions: List<Question>,
) {
    fun acceptsResponses(now: Instant): Boolean =
        status == SurveyStatus.ACTIVE && endsAt != null && now.isBefore(endsAt)

    val isFinished: Boolean get() = status == SurveyStatus.CLOSED || status == SurveyStatus.ARCHIVED
}
