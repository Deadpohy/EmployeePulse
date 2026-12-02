package ru.otklik.server.surveys.service

import org.slf4j.LoggerFactory
import ru.otklik.server.common.Actor
import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import ru.otklik.server.common.Role
import ru.otklik.server.common.TransactionRunner
import ru.otklik.server.common.conflict
import ru.otklik.server.common.forbidden
import ru.otklik.server.common.invalidField
import ru.otklik.server.common.notFound
import ru.otklik.server.common.validate
import ru.otklik.server.identity.service.UserDirectory
import java.time.Clock
import java.time.Duration

class SurveyAuthoringService(
    private val tx: TransactionRunner,
    private val surveys: SurveyRepository,
    private val participation: ParticipationRepository,
    private val responses: ResponseRepository,
    private val directory: UserDirectory,
    private val notifier: SurveyNotifier,
    private val access: SurveyAccessPolicy,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(SurveyAuthoringService::class.java)

    fun create(actor: Actor, draft: SurveyDraft): SurveyOverview {
        val valid = draft.validated()
        val overview = tx.inTransaction {
            checkAudience(actor, valid.audienceDepartmentIds)
            val id = surveys.create(actor.userId, valid, clock.instant())
            SurveyOverview(loadSurvey(id), participation = null, report = null)
        }
        log.info("Создан черновик опроса id={}, автор id={}", overview.survey.id, actor.userId)
        return overview
    }

    fun update(actor: Actor, surveyId: Long, expectedVersion: Long, draft: SurveyDraft): SurveyOverview {
        val valid = draft.validated()
        return tx.inTransaction {
            val survey = loadManaged(actor, surveyId)
            requireDraft(survey)
            if (survey.version != expectedVersion) throw versionConflict(survey.version)
            checkAudience(actor, valid.audienceDepartmentIds)
            if (!surveys.updateDraft(surveyId, expectedVersion, valid)) throw versionConflict(null)
            SurveyOverview(loadSurvey(surveyId), participation = null, report = null)
        }
    }

    fun delete(actor: Actor, surveyId: Long) {
        tx.inTransaction {
            requireDraft(loadManaged(actor, surveyId))
            if (!surveys.deleteDraft(surveyId)) throw notDraft()
        }
        log.info("Удалён черновик опроса id={}", surveyId)
    }

    fun publish(actor: Actor, surveyId: Long): SurveyOverview {
        val (overview, invited) = tx.inTransaction {
            val survey = loadManaged(actor, surveyId)
            requireDraft(survey)

            val tree = directory.departmentTree()
            val departments = if (survey.audienceDepartmentIds.isEmpty()) {
                null
            } else {
                tree.subtreeOf(
                    survey.audienceDepartmentIds,
                )
            }
            val participantIds = directory.activeUsers(departments).map { it.id }
            if (participantIds.isEmpty()) {
                throw conflict("EMPTY_AUDIENCE", "В аудитории опроса нет ни одного активного сотрудника")
            }

            val now = clock.instant()
            val endsAt = now.plus(Duration.ofDays(survey.durationDays.toLong()))
            if (!surveys.markPublished(surveyId, now, endsAt)) throw notDraft()
            participation.addParticipants(surveyId, participantIds)

            val published = loadSurvey(surveyId)
            notifier.invited(published, participantIds)
            SurveyOverview(published, participation.stats(surveyId), report = null) to participantIds.size
        }
        log.info("Опубликован опрос id={}, приглашено сотрудников: {}", surveyId, invited)
        return overview
    }

    fun close(actor: Actor, surveyId: Long): SurveyOverview {
        val overview = tx.inTransaction {
            val survey = loadManaged(actor, surveyId)
            if (survey.status != SurveyStatus.ACTIVE || !surveys.markClosed(surveyId, clock.instant())) {
                throw conflict("SURVEY_NOT_ACTIVE", "Завершить можно только активный опрос")
            }
            SurveyOverview(loadSurvey(surveyId), participation.stats(surveyId), report = null)
        }
        log.info("Опрос id={} завершён досрочно пользователем id={}", surveyId, actor.userId)
        return overview
    }

    fun archive(actor: Actor, surveyId: Long): SurveyOverview = tx.inTransaction {
        val survey = loadManaged(actor, surveyId)
        if (survey.status != SurveyStatus.CLOSED || !surveys.markArchived(surveyId)) {
            throw conflict("SURVEY_NOT_CLOSED", "В архив можно отправить только завершённый опрос")
        }
        SurveyOverview(loadSurvey(surveyId), participation.stats(surveyId), surveys.findReport(surveyId))
    }

    fun publishReport(actor: Actor, surveyId: Long, body: String): SurveyReport {
        validate { text(body, "body", max = 10_000) }
        val (report, notified) = tx.inTransaction {
            val survey = loadManaged(actor, surveyId)
            if (!survey.isFinished) {
                throw conflict("SURVEY_NOT_CLOSED", "Итоги публикуются после завершения опроса")
            }
            if (responses.count(surveyId) < SurveyResultsCalculator.MIN_GROUP_SIZE) {
                throw conflict(
                    "NOT_ENOUGH_RESPONSES",
                    "Итоги можно опубликовать, если ответов не меньше ${SurveyResultsCalculator.MIN_GROUP_SIZE}",
                )
            }
            if (surveys.findReport(surveyId) != null) throw reportExists()

            val report = SurveyReport(surveyId, actor.userId, body.trim(), clock.instant())
            surveys.insertReport(report)
            val participantIds = participation.participantIds(surveyId)
            notifier.reportPublished(survey, participantIds, report)
            report to participantIds.size
        }
        log.info("Опубликованы итоги опроса id={}, уведомлено участников: {}", surveyId, notified)
        return report
    }

    fun overview(actor: Actor, surveyId: Long): SurveyOverview = tx.inTransaction {
        val survey = loadManaged(actor, surveyId)
        val stats = if (survey.status == SurveyStatus.DRAFT) null else participation.stats(surveyId)
        SurveyOverview(survey, stats, surveys.findReport(surveyId))
    }

    fun listManaged(actor: Actor, page: PageRequest): Page<Survey> = tx.inTransaction {
        surveys.listByAuthor(if (actor.role == Role.HR) null else actor.userId, page)
    }

    private fun checkAudience(actor: Actor, audience: Set<Long>) {
        val tree = directory.departmentTree()
        val unknown = audience.filterNot { it in tree }
        if (unknown.isNotEmpty()) {
            throw invalidField("audienceDepartmentIds", "Отделы не найдены: ${unknown.sorted().joinToString()}")
        }
        if (!access.canCreateFor(actor, audience, tree)) {
            val message = if (actor.role == Role.ADMIN) {
                "Администратор не проводит опросы"
            } else {
                "Руководитель проводит опросы только в своих отделах; опрос для всей компании создаёт HR"
            }
            throw forbidden("AUDIENCE_FORBIDDEN", message)
        }
    }

    private fun loadSurvey(id: Long): Survey = surveys.findById(id) ?: throw surveyNotFound()

    private fun loadManaged(actor: Actor, id: Long): Survey {
        val survey = loadSurvey(id)
        if (!access.canManage(actor, survey)) throw surveyNotFound()
        return survey
    }

    private fun requireDraft(survey: Survey) {
        if (survey.status != SurveyStatus.DRAFT) throw notDraft()
    }

    private fun notDraft() = conflict("SURVEY_NOT_DRAFT", "Действие доступно только для черновика")

    private fun versionConflict(actualVersion: Long?) = conflict(
        "VERSION_CONFLICT",
        "Опрос уже изменил кто-то другой. Загрузите актуальную версию" +
            (actualVersion?.let { " (version = $it)" } ?: "") + " и повторите правку",
    )

    private fun reportExists() = conflict("REPORT_ALREADY_PUBLISHED", "Итоги этого опроса уже опубликованы")
}

internal fun surveyNotFound() = notFound("SURVEY_NOT_FOUND", "Опрос не найден")
