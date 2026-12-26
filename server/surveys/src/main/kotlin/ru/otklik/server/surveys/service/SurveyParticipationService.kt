package ru.otklik.server.surveys.service

import org.slf4j.LoggerFactory
import ru.otklik.server.common.Actor
import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import ru.otklik.server.common.TransactionRunner
import ru.otklik.server.common.conflict
import ru.otklik.server.identity.service.UserDirectory
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

class SurveyParticipationService(
    private val tx: TransactionRunner,
    private val surveys: SurveyRepository,
    private val participation: ParticipationRepository,
    private val responses: ResponseRepository,
    private val directory: UserDirectory,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(SurveyParticipationService::class.java)

    fun listAssigned(actor: Actor, page: PageRequest): Page<AssignedSurvey> =
        tx.inTransaction { participation.listAssigned(actor.userId, page) }

    fun form(actor: Actor, surveyId: Long): SurveyForm = tx.inTransaction {
        val survey = surveys.findById(surveyId) ?: throw surveyNotFound()
        if (!participation.isParticipant(surveyId, actor.userId)) throw surveyNotFound()
        val responded = participation.hasResponded(surveyId, actor.userId)
        val myAnswers = if (!survey.isAnonymous &&
            responded
        ) {
            responses.findNamed(surveyId, actor.userId)?.answers
        } else {
            null
        }
        SurveyForm(survey, responded, myAnswers)
    }

    fun submit(actor: Actor, surveyId: Long, answers: List<SubmittedAnswer>): SubmitOutcome {
        val outcome = tx.inTransaction {
            val survey = surveys.findById(surveyId) ?: throw surveyNotFound()
            if (!participation.isParticipant(surveyId, actor.userId)) throw surveyNotFound()

            val now = clock.instant()
            if (!survey.acceptsResponses(now)) {
                throw conflict("SURVEY_NOT_ACTIVE", "Опрос не принимает ответы: он ещё не опубликован или уже завершён")
            }
            val valid = AnswerValidator.validate(survey.questions, answers)
            val today = LocalDate.ofInstant(now, ZoneOffset.UTC)

            if (participation.markResponded(surveyId, actor.userId)) {
                val departmentId = directory.findById(actor.userId)?.departmentId
                val respondentId = if (survey.isAnonymous) null else actor.userId
                responses.insert(surveyId, respondentId, departmentId, today, valid)
                SubmitOutcome.CREATED
            } else {
                if (survey.isAnonymous) {
                    throw conflict(
                        "ALREADY_RESPONDED",
                        "Вы уже ответили на этот анонимный опрос. Анонимный ответ нельзя изменить: он не связан с вами",
                    )
                }
                val existing = responses.findNamedForUpdate(surveyId, actor.userId)
                    ?: error("Участник отмечен как ответивший, но ответа нет: опрос $surveyId")
                responses.replaceAnswers(existing.id, valid, today)
                SubmitOutcome.UPDATED
            }
        }
        log.info("Опрос id={}: ответ {}", surveyId, if (outcome == SubmitOutcome.CREATED) "сохранён" else "изменён")
        return outcome
    }
}
