package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable
import ru.otklik.server.surveys.service.QuestionType

@Serializable
data class QuestionRequest(
    val type: QuestionType,
    val text: String,
    val required: Boolean = true,
    val options: List<String> = emptyList(),
)
