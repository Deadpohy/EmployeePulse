package ru.otklik.server.surveys.infra

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import ru.otklik.server.surveys.service.AnswerValue
import ru.otklik.server.surveys.service.ChoiceAnswer
import ru.otklik.server.surveys.service.ResponseRecord
import ru.otklik.server.surveys.service.ResponseRepository
import ru.otklik.server.surveys.service.ScoreAnswer
import ru.otklik.server.surveys.service.StoredResponse
import ru.otklik.server.surveys.service.SubmittedAnswer
import ru.otklik.server.surveys.service.TextAnswer
import java.time.LocalDate

class ExposedResponseRepository : ResponseRepository {
    override fun insert(
        surveyId: Long,
        respondentId: Long?,
        departmentId: Long?,
        submittedOn: LocalDate,
        answers: List<SubmittedAnswer>,
    ): Long {
        val id = SurveyResponsesTable.insert {
            it[SurveyResponsesTable.surveyId] = surveyId
            it[SurveyResponsesTable.respondentId] = respondentId
            it[SurveyResponsesTable.departmentId] = departmentId
            it[SurveyResponsesTable.submittedOn] = submittedOn
        }[SurveyResponsesTable.id]
        insertAnswers(id, answers)
        return id
    }

    override fun findNamedForUpdate(surveyId: Long, respondentId: Long): StoredResponse? =
        findNamed(surveyId, respondentId, lock = true)

    override fun findNamed(surveyId: Long, respondentId: Long): StoredResponse? =
        findNamed(surveyId, respondentId, lock = false)

    override fun replaceAnswers(responseId: Long, answers: List<SubmittedAnswer>, submittedOn: LocalDate) {
        SurveyAnswersTable.deleteWhere { SurveyAnswersTable.responseId eq responseId }
        insertAnswers(responseId, answers)
        SurveyResponsesTable.update({ SurveyResponsesTable.id eq responseId }) {
            it[SurveyResponsesTable.submittedOn] = submittedOn
        }
    }

    override fun loadRecords(surveyId: Long, departmentIds: Set<Long>?): List<ResponseRecord> {
        if (departmentIds != null && departmentIds.isEmpty()) return emptyList()
        val ofSurvey = SurveyResponsesTable.surveyId eq surveyId
        val condition = if (departmentIds == null) {
            ofSurvey
        } else {
            ofSurvey and (SurveyResponsesTable.departmentId inList departmentIds)
        }
        val rows = SurveyResponsesTable.selectAll().where(condition).toList()
        val answers = loadAnswers(rows.map { it[SurveyResponsesTable.id] })
        return rows.map { row ->
            ResponseRecord(
                departmentId = row[SurveyResponsesTable.departmentId],
                answers = answers[row[SurveyResponsesTable.id]].orEmpty().associate { it.questionId to it.value },
            )
        }
    }

    override fun count(surveyId: Long): Long =
        SurveyResponsesTable.selectAll().where { SurveyResponsesTable.surveyId eq surveyId }.count()

    private fun findNamed(surveyId: Long, respondentId: Long, lock: Boolean): StoredResponse? {
        val query = SurveyResponsesTable.selectAll()
            .where {
                (SurveyResponsesTable.surveyId eq surveyId) and (SurveyResponsesTable.respondentId eq respondentId)
            }
        val row = (if (lock) query.forUpdate(ForUpdateOption.ForUpdate) else query).singleOrNull() ?: return null
        val id = row[SurveyResponsesTable.id]
        return StoredResponse(id, loadAnswers(listOf(id))[id].orEmpty())
    }

    private fun insertAnswers(responseId: Long, answers: List<SubmittedAnswer>) {
        SurveyAnswersTable.batchInsert(answers, shouldReturnGeneratedValues = false) { answer ->
            this[SurveyAnswersTable.responseId] = responseId
            this[SurveyAnswersTable.questionId] = answer.questionId
            val value = answer.value
            this[SurveyAnswersTable.score] = (value as? ScoreAnswer)?.value?.toShort()
            this[SurveyAnswersTable.selectedOptions] =
                (value as? ChoiceAnswer)?.optionIndexes?.map { it.toShort() }
            this[SurveyAnswersTable.textValue] = (value as? TextAnswer)?.value
        }
    }

    private fun loadAnswers(responseIds: List<Long>): Map<Long, List<SubmittedAnswer>> =
        responseIds.chunked(ID_BATCH_SIZE)
            .flatMap { chunk ->
                SurveyAnswersTable.selectAll().where { SurveyAnswersTable.responseId inList chunk }.toList()
            }
            .groupBy({
                it[SurveyAnswersTable.responseId]
            }, { SubmittedAnswer(it[SurveyAnswersTable.questionId], it.toValue()) })

    private fun ResultRow.toValue(): AnswerValue {
        val score = this[SurveyAnswersTable.score]
        val options = this[SurveyAnswersTable.selectedOptions]
        return when {
            score != null -> ScoreAnswer(score.toInt())
            options != null -> ChoiceAnswer(options.map { it.toInt() })
            else -> TextAnswer(this[SurveyAnswersTable.textValue].orEmpty())
        }
    }

    private companion object {
        const val ID_BATCH_SIZE = 10_000
    }
}
