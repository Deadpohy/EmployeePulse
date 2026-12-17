package ru.otklik.server.surveys.service

import java.time.Instant

data class SurveyReport(val surveyId: Long, val authorId: Long, val body: String, val publishedAt: Instant)
