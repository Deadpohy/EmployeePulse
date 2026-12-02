package ru.otklik.server

import org.jetbrains.exposed.v1.jdbc.Database
import ru.otklik.server.common.AppConfig
import ru.otklik.server.common.ExposedTransactionRunner
import ru.otklik.server.identity.IdentityServices
import ru.otklik.server.mail.MailServices
import ru.otklik.server.surveys.SurveysServices
import java.time.Clock

class Services(config: AppConfig, clock: Clock, database: Database) {
    private val tx = ExposedTransactionRunner(database)
    val identity = IdentityServices(config, tx, clock)
    val directory = identity.directory
    val mailbox = MailServices(tx, directory, config.company.mailDomain, clock)
    val mail = mailbox.mail
    val systemMailer = mailbox.systemMailer
    val surveys =
        SurveysServices(tx, directory, { ids, subject, body, link ->
            systemMailer.send(ids, subject, body, link)
        }, clock)
    val surveyLifecycle = surveys.surveyLifecycle
    val surveyParticipation = surveys.surveyParticipation
    val surveyAuthoring = surveys.surveyAuthoring
}
