package ru.otklik.server.surveys.service

import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import java.time.Instant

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
