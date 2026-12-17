package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable

@Serializable
data class AnswerDto(
    val questionId: Long,
    val score: Int? = null,
    val selectedOptions: List<Int>? = null,
    val text: String? = null,
)
