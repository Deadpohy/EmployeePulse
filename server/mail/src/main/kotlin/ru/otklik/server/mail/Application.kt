package ru.otklik.server.mail

import io.ktor.server.application.Application
import ru.otklik.server.common.DatabaseSettings
import ru.otklik.server.common.JobSettings
import ru.otklik.server.common.databaseSettings
import ru.otklik.server.common.jobSettings
import ru.otklik.server.common.launchBackgroundJobs
import ru.otklik.server.common.remoteDirectory
import ru.otklik.server.common.restApi
import ru.otklik.server.common.serviceDatabase
import ru.otklik.server.mail.api.mailRoutes
import ru.otklik.server.mail.infra.NotificationInbox
import ru.otklik.server.mail.infra.consumeNotifications
import java.time.Clock

fun Application.module() {
    val config = environment.config
    startMail(
        config.databaseSettings(),
        config.jobSettings(),
        Clock.systemUTC(),
        System.getenv("IDENTITY_TARGET") ?: "localhost:9090",
        System.getenv("KAFKA_BROKERS") ?: "localhost:9092",
        config.property("company.mailDomain").getString().lowercase(),
    )
}

fun Application.startMail(
    database: DatabaseSettings,
    jobs: JobSettings,
    clock: Clock,
    identityTarget: String,
    brokers: String,
    mailDomain: String,
) {
    val tx = serviceDatabase(database)
    val directory = remoteDirectory(identityTarget)
    val services = MailServices(tx, directory, mailDomain, clock)
    restApi(directory::authenticate) { mailRoutes(services.mail, services.mailingLists) }
    consumeNotifications(brokers, NotificationInbox(tx, services.systemMailer))
    launchBackgroundJobs(jobs, listOf(services.trashCleanup))
}
