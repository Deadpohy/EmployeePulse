package ru.otklik.server.surveys.service

data class SurveyResults(val responseCount: Int?, val questions: List<QuestionResult>) {
    val suppressed: Boolean get() = responseCount == null
}
