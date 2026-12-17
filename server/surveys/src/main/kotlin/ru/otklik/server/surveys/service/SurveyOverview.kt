package ru.otklik.server.surveys.service

data class SurveyOverview(val survey: Survey, val participation: ParticipationStats?, val report: SurveyReport?)
