package ru.otklik.server

import org.jetbrains.exposed.v1.jdbc.Database
import ru.otklik.server.common.AppConfig
import ru.otklik.server.common.ExposedTransactionRunner
import ru.otklik.server.identity.infra.ExposedDepartmentRepository
import ru.otklik.server.identity.infra.ExposedUserRepository
import ru.otklik.server.identity.infra.JwtTokenService
import ru.otklik.server.identity.infra.Pbkdf2PasswordHasher
import ru.otklik.server.identity.service.AuthService
import ru.otklik.server.identity.service.BootstrapService
import ru.otklik.server.identity.service.OrgAdminService
import ru.otklik.server.identity.service.UserDirectory
import ru.otklik.server.mail.infra.ExposedMailRepository
import ru.otklik.server.mail.infra.ExposedMailingListRepository
import ru.otklik.server.mail.service.MailService
import ru.otklik.server.mail.service.MailingListService
import ru.otklik.server.mail.service.SystemMailer
import ru.otklik.server.mail.service.TrashCleanupJob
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

class Services(config: AppConfig, clock: Clock, database: Database) {
    private val tx = ExposedTransactionRunner(database)
    private val mailDomain = config.company.mailDomain

    private val users = ExposedUserRepository()
    private val departments = ExposedDepartmentRepository()
    private val passwordHasher = Pbkdf2PasswordHasher(config.security.passwordHashIterations)

    val auth = AuthService(tx, users, passwordHasher, JwtTokenService(config.security, clock))
    val directory = UserDirectory(tx, users, departments)
    val org = OrgAdminService(tx, users, departments, passwordHasher, mailDomain, clock)
    val bootstrap = BootstrapService(tx, users, departments, passwordHasher, mailDomain, clock)

    private val messages = ExposedMailRepository()
    private val mailingListRepository = ExposedMailingListRepository()

    val mail = MailService(tx, messages, mailingListRepository, directory, clock)
    val mailingLists = MailingListService(tx, mailingListRepository, directory, mailDomain, clock)
    val systemMailer = SystemMailer(tx, messages, clock)
    val trashCleanup = TrashCleanupJob(mail)

    private val surveys = ExposedSurveyRepository()
    private val participation = ExposedParticipationRepository()
    private val responses = ExposedResponseRepository()
    private val notifier = SurveyNotifier(systemMailer)
    private val access = SurveyAccessPolicy()

    val surveyAuthoring =
        SurveyAuthoringService(tx, surveys, participation, responses, directory, notifier, access, clock)
    val surveyParticipation = SurveyParticipationService(tx, surveys, participation, responses, directory, clock)
    val surveyResults = SurveyResultsService(tx, surveys, participation, responses, directory, access)
    val surveyLifecycle = SurveyLifecycleJob(tx, surveys, participation, notifier, clock)
}
