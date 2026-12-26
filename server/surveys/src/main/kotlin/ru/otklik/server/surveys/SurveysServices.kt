package ru.otklik.server.surveys

import ru.otklik.server.common.NotificationSink
import ru.otklik.server.common.TransactionRunner
import ru.otklik.server.identity.service.UserDirectory
import ru.otklik.server.surveys.infra.ExposedParticipationRepository
import ru.otklik.server.surveys.infra.ExposedResponseRepository
import ru.otklik.server.surveys.infra.ExposedSurveyRepository
import ru.otklik.server.surveys.service.SurveyAccessPolicy
import ru.otklik.server.surveys.service.SurveyAuthoringService
import ru.otklik.server.surveys.service.SurveyLifecycleJob
import ru.otklik.server.surveys.service.SurveyNotifier
import ru.otklik.server.surveys.service.SurveyParticipationService
import ru.otklik.server.surveys.service.SurveyResultsService
import java.time.Clock

class SurveysServices(tx: TransactionRunner, directory: UserDirectory, sink: NotificationSink, clock: Clock) {
    private val surveys = ExposedSurveyRepository()
    private val participation = ExposedParticipationRepository()
    private val responses = ExposedResponseRepository()
    private val notifier = SurveyNotifier(sink)
    private val access = SurveyAccessPolicy()

    val surveyAuthoring =
        SurveyAuthoringService(tx, surveys, participation, responses, directory, notifier, access, clock)
    val surveyParticipation = SurveyParticipationService(tx, surveys, participation, responses, directory, clock)
    val surveyResults = SurveyResultsService(tx, surveys, participation, responses, directory, access)
    val surveyLifecycle = SurveyLifecycleJob(tx, surveys, participation, notifier, clock)
}
