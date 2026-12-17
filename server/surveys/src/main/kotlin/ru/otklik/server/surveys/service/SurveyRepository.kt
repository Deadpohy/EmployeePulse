package ru.otklik.server.surveys.service

import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import java.time.Instant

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
