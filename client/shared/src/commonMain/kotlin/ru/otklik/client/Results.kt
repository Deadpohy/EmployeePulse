package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class Results(
    val title: String,
    val minGroupSize: Int,
    val suppressed: Boolean,
    val responseCount: Int?,
    val questions: List<QuestionResult>,
)
