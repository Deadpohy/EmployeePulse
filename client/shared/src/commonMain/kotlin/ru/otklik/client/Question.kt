package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class Question(
    val type: QuestionType = QuestionType.SCALE,
    val text: String = "",
    val required: Boolean = true,
    val options: List<String> = emptyList(),
    val id: Long = 0,
)
