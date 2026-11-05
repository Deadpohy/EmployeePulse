package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.updateReturning
import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import ru.otklik.server.common.conflict
import ru.otklik.server.common.onUniqueViolation
import ru.otklik.server.common.toDbTime
import ru.otklik.server.surveys.service.Question
import ru.otklik.server.surveys.service.Survey
import ru.otklik.server.surveys.service.SurveyDraft
import ru.otklik.server.surveys.service.SurveyReport
import ru.otklik.server.surveys.service.SurveyRepository
import ru.otklik.server.surveys.service.SurveyStatus
import java.time.Instant

class ExposedSurveyRepository : SurveyRepository {
    override fun create(authorId: Long, draft: SurveyDraft, createdAt: Instant): Long {
        val id = SurveysTable.insert {
            it[SurveysTable.authorId] = authorId
            it[SurveysTable.title] = draft.title
            it[SurveysTable.description] = draft.description
            it[SurveysTable.isAnonymous] = draft.isAnonymous
            it[SurveysTable.status] = SurveyStatus.DRAFT
            it[SurveysTable.durationDays] = draft.durationDays.toShort()
            it[SurveysTable.version] = 0L
            it[SurveysTable.createdAt] = createdAt.toDbTime()
        }[SurveysTable.id]
        insertAudience(id, draft.audienceDepartmentIds)
        insertQuestions(id, draft)
        return id
    }

    override fun findById(id: Long): Survey? {
        val row = SurveysTable.selectAll().where { SurveysTable.id eq id }.singleOrNull() ?: return null
        val audience = SurveyAudienceTable.selectAll()
            .where { SurveyAudienceTable.surveyId eq id }
            .map { it[SurveyAudienceTable.departmentId] }
            .toSet()
        val questions = SurveyQuestionsTable.selectAll()
            .where { SurveyQuestionsTable.surveyId eq id }
            .orderBy(SurveyQuestionsTable.position)
            .map { it.toQuestion() }
        return row.toSurvey(audience, questions)
    }

    override fun listByAuthor(authorId: Long?, page: PageRequest): Page<Survey> {
        val condition: Op<Boolean> = if (authorId == null) Op.TRUE else SurveysTable.authorId eq authorId
        val total = SurveysTable.selectAll().where(condition).count()
        val rows = SurveysTable.selectAll()
            .where(condition)
            .orderBy(SurveysTable.createdAt to SortOrder.DESC, SurveysTable.id to SortOrder.DESC)
            .limit(page.limit)
            .offset(page.offset)
            .toList()
        val audiences = audiencesOf(rows.map { it[SurveysTable.id] })
        val items = rows.map { it.toSurvey(audiences[it[SurveysTable.id]].orEmpty(), questions = emptyList()) }
        return Page(items, total, page.limit, page.offset)
    }

    override fun updateDraft(id: Long, expectedVersion: Long, draft: SurveyDraft): Boolean {
        val updated = SurveysTable.update({
            (SurveysTable.id eq id) and
                (SurveysTable.version eq expectedVersion) and
                (SurveysTable.status eq SurveyStatus.DRAFT)
        }) {
            it[SurveysTable.title] = draft.title
            it[SurveysTable.description] = draft.description
            it[SurveysTable.isAnonymous] = draft.isAnonymous
            it[SurveysTable.durationDays] = draft.durationDays.toShort()
            it[SurveysTable.version] = expectedVersion + 1
        }
        if (updated == 0) return false

        SurveyAudienceTable.deleteWhere { SurveyAudienceTable.surveyId eq id }
        SurveyQuestionsTable.deleteWhere { SurveyQuestionsTable.surveyId eq id }
        insertAudience(id, draft.audienceDepartmentIds)
        insertQuestions(id, draft)
        return true
    }

    override fun deleteDraft(id: Long): Boolean =
        SurveysTable.deleteWhere { (SurveysTable.id eq id) and (SurveysTable.status eq SurveyStatus.DRAFT) } > 0

    override fun markPublished(id: Long, publishedAt: Instant, endsAt: Instant): Boolean =
        SurveysTable.update({ (SurveysTable.id eq id) and (SurveysTable.status eq SurveyStatus.DRAFT) }) {
            it[SurveysTable.status] = SurveyStatus.ACTIVE
            it[SurveysTable.publishedAt] = publishedAt.toDbTime()
            it[SurveysTable.endsAt] = endsAt.toDbTime()
        } > 0

    override fun markClosed(id: Long, closedAt: Instant): Boolean =
        SurveysTable.update({ (SurveysTable.id eq id) and (SurveysTable.status eq SurveyStatus.ACTIVE) }) {
            it[SurveysTable.status] = SurveyStatus.CLOSED
            it[SurveysTable.closedAt] = closedAt.toDbTime()
        } > 0

    override fun markArchived(id: Long): Boolean =
        SurveysTable.update({ (SurveysTable.id eq id) and (SurveysTable.status eq SurveyStatus.CLOSED) }) {
            it[SurveysTable.status] = SurveyStatus.ARCHIVED
        } > 0

    override fun closeExpired(now: Instant): List<Long> =
        SurveysTable.updateReturning(
            listOf(SurveysTable.id),
            where = { (SurveysTable.status eq SurveyStatus.ACTIVE) and (SurveysTable.endsAt lessEq now.toDbTime()) },
        ) {
            it[SurveysTable.status] = SurveyStatus.CLOSED
            it[SurveysTable.closedAt] = now.toDbTime()
        }.map { it[SurveysTable.id] }

    override fun findActiveEndingBetween(now: Instant, until: Instant): List<Survey> =
        SurveysTable.selectAll()
            .where {
                (SurveysTable.status eq SurveyStatus.ACTIVE) and
                    (SurveysTable.endsAt greater now.toDbTime()) and
                    (SurveysTable.endsAt lessEq until.toDbTime())
            }
            .map { it.toSurvey(audience = emptySet(), questions = emptyList()) }

    override fun findReport(surveyId: Long): SurveyReport? =
        SurveyReportsTable.selectAll()
            .where { SurveyReportsTable.surveyId eq surveyId }
            .singleOrNull()
            ?.let {
                SurveyReport(
                    surveyId = it[SurveyReportsTable.surveyId],
                    authorId = it[SurveyReportsTable.authorId],
                    body = it[SurveyReportsTable.body],
                    publishedAt = it[SurveyReportsTable.publishedAt].toInstant(),
                )
            }

    override fun insertReport(report: SurveyReport) {
        onUniqueViolation(
            "uq_survey_reports__survey_id",
            { conflict("REPORT_ALREADY_PUBLISHED", "Итоги этого опроса уже опубликованы") },
        ) {
            SurveyReportsTable.insert {
                it[SurveyReportsTable.surveyId] = report.surveyId
                it[SurveyReportsTable.authorId] = report.authorId
                it[SurveyReportsTable.body] = report.body
                it[SurveyReportsTable.publishedAt] = report.publishedAt.toDbTime()
            }
        }
    }

    private fun insertAudience(surveyId: Long, departmentIds: Set<Long>) {
        SurveyAudienceTable.batchInsert(departmentIds, shouldReturnGeneratedValues = false) { departmentId ->
            this[SurveyAudienceTable.surveyId] = surveyId
            this[SurveyAudienceTable.departmentId] = departmentId
        }
    }

    private fun insertQuestions(surveyId: Long, draft: SurveyDraft) {
        SurveyQuestionsTable.batchInsert(draft.questions.withIndex(), shouldReturnGeneratedValues = false) { (index, question) ->
            this[SurveyQuestionsTable.surveyId] = surveyId
            this[SurveyQuestionsTable.position] = (index + 1).toShort()
            this[SurveyQuestionsTable.type] = question.type
            this[SurveyQuestionsTable.questionText] = question.text
            this[SurveyQuestionsTable.isRequired] = question.required
            this[SurveyQuestionsTable.answerOptions] = if (question.type.isChoice) question.options else null
        }
    }

    private fun audiencesOf(surveyIds: List<Long>): Map<Long, Set<Long>> {
        if (surveyIds.isEmpty()) return emptyMap()
        return SurveyAudienceTable.selectAll()
            .where { SurveyAudienceTable.surveyId inList surveyIds }
            .toList()
            .groupBy({ it[SurveyAudienceTable.surveyId] }, { it[SurveyAudienceTable.departmentId] })
            .mapValues { (_, ids) -> ids.toSet() }
    }

    private fun ResultRow.toQuestion() = Question(
        id = this[SurveyQuestionsTable.id],
        position = this[SurveyQuestionsTable.position].toInt(),
        type = this[SurveyQuestionsTable.type],
        text = this[SurveyQuestionsTable.questionText],
        required = this[SurveyQuestionsTable.isRequired],
        options = this[SurveyQuestionsTable.answerOptions].orEmpty(),
    )
}

internal fun ResultRow.toSurvey(audience: Set<Long>, questions: List<Question>) = Survey(
    id = this[SurveysTable.id],
    authorId = this[SurveysTable.authorId],
    title = this[SurveysTable.title],
    description = this[SurveysTable.description],
    isAnonymous = this[SurveysTable.isAnonymous],
    status = this[SurveysTable.status],
    durationDays = this[SurveysTable.durationDays].toInt(),
    audienceDepartmentIds = audience,
    version = this[SurveysTable.version],
    createdAt = this[SurveysTable.createdAt].toInstant(),
    publishedAt = this[SurveysTable.publishedAt]?.toInstant(),
    endsAt = this[SurveysTable.endsAt]?.toInstant(),
    closedAt = this[SurveysTable.closedAt]?.toInstant(),
    questions = questions,
)
