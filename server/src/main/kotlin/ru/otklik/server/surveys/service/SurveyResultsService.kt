package ru.otklik.server.surveys.service

import ru.otklik.server.common.Actor
import ru.otklik.server.common.TransactionRunner
import ru.otklik.server.common.conflict
import ru.otklik.server.common.forbidden
import ru.otklik.server.common.invalidField
import ru.otklik.server.identity.service.UserDirectory

class SurveyResultsService(
    private val tx: TransactionRunner,
    private val surveys: SurveyRepository,
    private val participation: ParticipationRepository,
    private val responses: ResponseRepository,
    private val directory: UserDirectory,
    private val access: SurveyAccessPolicy,
) {
    fun results(actor: Actor, surveyId: Long, departmentId: Long?): SurveyResultsView = tx.inTransaction {
        val survey = surveys.findById(surveyId) ?: throw surveyNotFound()
        val tree = directory.departmentTree()
        if (departmentId != null && departmentId !in tree) {
            throw invalidField("departmentId", "Отдел не найден")
        }

        val isParticipant = participation.isParticipant(surveyId, actor.userId)
        val reportPublished = surveys.findReport(surveyId) != null
        val scope = access.resultsScope(actor, survey, tree, departmentId, isParticipant, reportPublished)
            ?: throw when {
                isParticipant && !reportPublished ->
                    forbidden("RESULTS_NOT_PUBLISHED", "Участникам результаты доступны после публикации итогов")
                isParticipant || tree.managedBy(actor.userId).isNotEmpty() ->
                    forbidden("RESULTS_FORBIDDEN", "Нет доступа к результатам этого среза")
                else -> surveyNotFound()
            }

        if (!survey.isFinished) {
            throw conflict("RESULTS_NOT_AVAILABLE", "Результаты доступны после завершения опроса")
        }

        val records = responses.loadRecords(surveyId, scope.departmentIds)
        SurveyResultsView(
            survey = survey,
            scope = scope,
            participation = if (scope.includeParticipation) participation.stats(surveyId) else null,
            results = SurveyResultsCalculator.calculate(survey.questions, records),
        )
    }
}
