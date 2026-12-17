package ru.otklik.server.surveys.service

data class SurveyResultsView(
    val survey: Survey,
    val scope: ResultsScope,
    val participation: ParticipationStats?,
    val results: SurveyResults,
)
