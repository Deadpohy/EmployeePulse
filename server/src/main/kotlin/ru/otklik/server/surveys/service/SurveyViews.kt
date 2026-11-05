package ru.otklik.server.surveys.service

data class SurveyOverview(
    val survey: Survey,
    val participation: ParticipationStats?,
    val report: SurveyReport?,
)

data class SurveyForm(
    val survey: Survey,
    val hasResponded: Boolean,
    val myAnswers: List<SubmittedAnswer>?,
) {
    val canEditResponse: Boolean get() = !survey.isAnonymous
}

data class SurveyResultsView(
    val survey: Survey,
    val scope: ResultsScope,
    val participation: ParticipationStats?,
    val results: SurveyResults,
)

enum class SubmitOutcome { CREATED, UPDATED }
