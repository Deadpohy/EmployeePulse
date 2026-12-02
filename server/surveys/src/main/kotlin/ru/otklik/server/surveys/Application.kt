package ru.otklik.server.surveys

import io.ktor.server.application.Application
import ru.otklik.server.common.DatabaseSettings
import ru.otklik.server.common.JobSettings
import ru.otklik.server.common.databaseSettings
import ru.otklik.server.common.jobSettings
import ru.otklik.server.common.launchBackgroundJobs
import ru.otklik.server.common.remoteDirectory
import ru.otklik.server.common.restApi
import ru.otklik.server.common.serviceDatabase
import ru.otklik.server.surveys.api.surveyRoutes
import ru.otklik.server.surveys.infra.NotificationOutbox
import ru.otklik.server.surveys.infra.publishNotifications
import java.time.Clock

fun Application.module() {
    val config = environment.config
    startSurveys(
        config.databaseSettings(),
        config.jobSettings(),
        Clock.systemUTC(),
        System.getenv("IDENTITY_TARGET") ?: "localhost:9090",
        System.getenv("KAFKA_BROKERS") ?: "localhost:9092",
    )
}

fun Application.startSurveys(
    database: DatabaseSettings,
    jobs: JobSettings,
    clock: Clock,
    identityTarget: String,
    brokers: String,
) {
    val tx = serviceDatabase(database)
    val directory = remoteDirectory(identityTarget)
    val outbox = NotificationOutbox(tx)
    val services = SurveysServices(tx, directory, outbox, clock)
    restApi(directory::authenticate) {
        surveyRoutes(services.surveyAuthoring, services.surveyParticipation, services.surveyResults)
    }
    publishNotifications(brokers, outbox)
    launchBackgroundJobs(jobs, listOf(services.surveyLifecycle))
}
