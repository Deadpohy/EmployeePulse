package ru.otklik.server

import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.log
import io.ktor.server.auth.authenticate
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import ru.otklik.server.common.AppConfig
import ru.otklik.server.common.DatabaseFactory
import ru.otklik.server.common.configureHttp
import ru.otklik.server.common.healthRoutes
import ru.otklik.server.common.launchBackgroundJobs
import ru.otklik.server.identity.api.AUTH_BEARER
import ru.otklik.server.identity.api.authRoutes
import ru.otklik.server.identity.api.configureSecurity
import ru.otklik.server.identity.api.identityRoutes
import ru.otklik.server.mail.api.mailRoutes
import ru.otklik.server.surveys.api.surveyRoutes
import java.time.Clock

fun Application.configureApp(config: AppConfig, clock: Clock): Services {
    log.info("Запуск «Отклика»: {}, домен почты @{}", config.database, config.company.mailDomain)

    val db = DatabaseFactory.connect(config.database)
    monitor.subscribe(ApplicationStopped) { db.close() }
    val services = Services(config, clock, db.database)

    configureHttp()
    configureSecurity(services.identity.auth::authenticate)
    routing {
        route("/api/v1") {
            healthRoutes()
            authRoutes(services.identity.auth)
            authenticate(AUTH_BEARER) {
                identityRoutes(services.identity.org, services.directory)
                mailRoutes(services.mail, services.mailbox.mailingLists)
                surveyRoutes(services.surveyAuthoring, services.surveyParticipation, services.surveys.surveyResults)
            }
        }
    }

    services.identity.bootstrap.ensureAdmin(config.bootstrap.adminEmail, config.bootstrap.adminPassword)
    if (config.bootstrap.seedDemoData) {
        val password = requireNotNull(config.bootstrap.demoPassword) { "Для демо-данных задайте DEMO_PASSWORD" }
        services.identity.bootstrap.seedDemoData(password)
    }

    launchBackgroundJobs(config.jobs, listOf(services.surveyLifecycle, services.mailbox.trashCleanup))
    return services
}
