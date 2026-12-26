package ru.otklik.server.surveys.service

data class QuestionResult(val question: Question, val answeredCount: Int?, val stats: QuestionStats?) {
    val suppressed: Boolean get() = stats == null
}
