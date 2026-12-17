package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable
import ru.otklik.server.surveys.service.QuestionType

@Serializable
data class QuestionDto(
    val id: Long,
    val position: Int,
    val type: QuestionType,
    val text: String,
    val required: Boolean,
    val options: List<String>,
)
