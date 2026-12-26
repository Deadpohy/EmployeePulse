package ru.otklik.server.surveys.service

data class QuestionDraft(val type: QuestionType, val text: String, val required: Boolean, val options: List<String>)
