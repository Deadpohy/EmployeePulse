package ru.otklik.server.surveys.service

import java.time.LocalDate

interface ResponseRepository {
    fun insert(
        surveyId: Long,
        respondentId: Long?,
        departmentId: Long?,
        submittedOn: LocalDate,
        answers: List<SubmittedAnswer>,
    ): Long

    fun findNamedForUpdate(surveyId: Long, respondentId: Long): StoredResponse?

    fun findNamed(surveyId: Long, respondentId: Long): StoredResponse?

    fun replaceAnswers(responseId: Long, answers: List<SubmittedAnswer>, submittedOn: LocalDate)

    fun loadRecords(surveyId: Long, departmentIds: Set<Long>?): List<ResponseRecord>

    fun count(surveyId: Long): Long
}
