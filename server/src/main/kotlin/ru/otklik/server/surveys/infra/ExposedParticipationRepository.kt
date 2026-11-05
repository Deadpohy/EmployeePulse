package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.updateReturning
import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import ru.otklik.server.common.toDbTime
import ru.otklik.server.surveys.service.AssignedSurvey
import ru.otklik.server.surveys.service.ParticipationRepository
import ru.otklik.server.surveys.service.ParticipationStats
import ru.otklik.server.surveys.service.SurveyStatus
import java.time.Instant

class ExposedParticipationRepository : ParticipationRepository {
    private val participantsWithSurveys = SurveyParticipantsTable.join(
        SurveysTable,
        JoinType.INNER,
        onColumn = SurveyParticipantsTable.surveyId,
        otherColumn = SurveysTable.id,
    )

    override fun addParticipants(surveyId: Long, userIds: Collection<Long>) {
        SurveyParticipantsTable.batchInsert(userIds.toSet(), shouldReturnGeneratedValues = false) { userId ->
            this[SurveyParticipantsTable.surveyId] = surveyId
            this[SurveyParticipantsTable.userId] = userId
            this[SurveyParticipantsTable.hasResponded] = false
            this[SurveyParticipantsTable.remindedAt] = null
        }
    }

    override fun isParticipant(surveyId: Long, userId: Long): Boolean =
        SurveyParticipantsTable.selectAll()
            .where { (SurveyParticipantsTable.surveyId eq surveyId) and (SurveyParticipantsTable.userId eq userId) }
            .count() > 0

    override fun hasResponded(surveyId: Long, userId: Long): Boolean =
        SurveyParticipantsTable.selectAll()
            .where { (SurveyParticipantsTable.surveyId eq surveyId) and (SurveyParticipantsTable.userId eq userId) }
            .singleOrNull()
            ?.get(SurveyParticipantsTable.hasResponded)
            ?: false

    override fun markResponded(surveyId: Long, userId: Long): Boolean =
        SurveyParticipantsTable.update({
            (SurveyParticipantsTable.surveyId eq surveyId) and
                (SurveyParticipantsTable.userId eq userId) and
                (SurveyParticipantsTable.hasResponded eq false)
        }) {
            it[SurveyParticipantsTable.hasResponded] = true
        } > 0

    override fun participantIds(surveyId: Long): List<Long> =
        SurveyParticipantsTable.selectAll()
            .where { SurveyParticipantsTable.surveyId eq surveyId }
            .map { it[SurveyParticipantsTable.userId] }

    override fun stats(surveyId: Long): ParticipationStats {
        val count = SurveyParticipantsTable.userId.count()
        val byFlag = SurveyParticipantsTable
            .select(SurveyParticipantsTable.hasResponded, count)
            .where { SurveyParticipantsTable.surveyId eq surveyId }
            .groupBy(SurveyParticipantsTable.hasResponded)
            .associate { it[SurveyParticipantsTable.hasResponded] to it[count] }
        val responded = byFlag[true] ?: 0L
        return ParticipationStats(invited = responded + (byFlag[false] ?: 0L), responded = responded)
    }

    override fun listAssigned(userId: Long, page: PageRequest): Page<AssignedSurvey> {
        val condition = (SurveyParticipantsTable.userId eq userId) and (SurveysTable.status neq SurveyStatus.DRAFT)
        val total = participantsWithSurveys.selectAll().where(condition).count()
        val items = participantsWithSurveys.selectAll()
            .where(condition)
            .orderBy(SurveysTable.publishedAt to SortOrder.DESC, SurveysTable.id to SortOrder.DESC)
            .limit(page.limit)
            .offset(page.offset)
            .map {
                AssignedSurvey(
                    survey = it.toSurvey(audience = emptySet(), questions = emptyList()),
                    hasResponded = it[SurveyParticipantsTable.hasResponded],
                )
            }
        return Page(items, total, page.limit, page.offset)
    }

    override fun claimReminders(surveyId: Long, now: Instant): List<Long> =
        SurveyParticipantsTable.updateReturning(
            listOf(SurveyParticipantsTable.userId),
            where = {
                (SurveyParticipantsTable.surveyId eq surveyId) and
                    (SurveyParticipantsTable.hasResponded eq false) and
                    SurveyParticipantsTable.remindedAt.isNull()
            },
        ) {
            it[SurveyParticipantsTable.remindedAt] = now.toDbTime()
        }.map { it[SurveyParticipantsTable.userId] }
}
