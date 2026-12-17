package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class Survey(
    val id: Long,
    val title: String,
    val status: String,
    val isAnonymous: Boolean,
    val description: String = "",
    val endsAt: String? = null,
    val questions: List<Question> = emptyList(),
    val participation: Participation? = null,
    val report: Report? = null,
    val hasResponded: Boolean = false,
    val myAnswers: List<Answer>? = null,
    val durationDays: Int = 7,
    val audienceDepartmentIds: List<Long> = emptyList(),
    val version: Long? = null,
) {
    val closed get() = status == "CLOSED" || status == "ARCHIVED"
    val editable get() = status == "ACTIVE" && (!hasResponded || !isAnonymous)
    val privacy get() = if (isAnonymous) "Анонимный" else "Именной"
}
