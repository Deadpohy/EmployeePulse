package ru.otklik.server.surveys.service

data class Question(
    val id: Long,
    val position: Int,
    val type: QuestionType,
    val text: String,
    val required: Boolean,
    val options: List<String>,
)
