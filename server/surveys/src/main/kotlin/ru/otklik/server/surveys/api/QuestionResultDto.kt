package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable
import ru.otklik.server.surveys.service.QuestionType

@Serializable
data class QuestionResultDto(
    val questionId: Long,
    val position: Int,
    val type: QuestionType,
    val text: String,
    val suppressed: Boolean,
    val answeredCount: Int?,
    val average: Double? = null,
    val enps: EnpsDto? = null,
    val distribution: List<ValueCountDto>? = null,
    val options: List<OptionCountDto>? = null,
    val textAnswers: List<String>? = null,
)
