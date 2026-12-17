package ru.otklik.server.surveys.service

data class SurveyForm(val survey: Survey, val hasResponded: Boolean, val myAnswers: List<SubmittedAnswer>?) {
    val canEditResponse: Boolean get() = !survey.isAnonymous
}
