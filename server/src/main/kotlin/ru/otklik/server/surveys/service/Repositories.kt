package ru.otklik.server.surveys.service

import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import java.time.Instant
import java.time.LocalDate

interface SurveyRepository {
    fun create(authorId: Long, draft: SurveyDraft, createdAt: Instant): Long

    fun findById(id: Long): Survey?

    fun listByAuthor(authorId: Long?, page: PageRequest): Page<Survey>

    fun updateDraft(id: Long, expectedVersion: Long, draft: SurveyDraft): Boolean

    fun deleteDraft(id: Long): Boolean

    fun markPublished(id: Long, publishedAt: Instant, endsAt: Instant): Boolean

    fun markClosed(id: Long, closedAt: Instant): Boolean

    fun markArchived(id: Long): Boolean

    fun closeExpired(now: Instant): List<Long>

    fun findActiveEndingBetween(now: Instant, until: Instant): List<Survey>

    fun findReport(surveyId: Long): SurveyReport?

    fun insertReport(report: SurveyReport)
}

data class AssignedSurvey(val survey: Survey, val hasResponded: Boolean)

interface ParticipationRepository {
    fun addParticipants(surveyId: Long, userIds: Collection<Long>)

    fun isParticipant(surveyId: Long, userId: Long): Boolean

    fun hasResponded(surveyId: Long, userId: Long): Boolean

    fun markResponded(surveyId: Long, userId: Long): Boolean

    fun participantIds(surveyId: Long): List<Long>

    fun stats(surveyId: Long): ParticipationStats

    fun listAssigned(userId: Long, page: PageRequest): Page<AssignedSurvey>

    fun claimReminders(surveyId: Long, now: Instant): List<Long>
}

data class StoredResponse(val id: Long, val answers: List<SubmittedAnswer>)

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
