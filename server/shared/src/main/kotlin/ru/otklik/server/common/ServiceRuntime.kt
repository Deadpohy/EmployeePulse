package ru.otklik.server.common

import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.auth.authenticate
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import ru.otklik.server.identity.api.AUTH_BEARER
import ru.otklik.server.identity.api.configureSecurity
import ru.otklik.server.identity.rpc.RemoteDirectory

fun Application.serviceDatabase(settings: DatabaseSettings): TransactionRunner {
    val db = DatabaseFactory.connect(settings)
    monitor.subscribe(ApplicationStopped) { db.close() }
    return ExposedTransactionRunner(db.database)
}

fun Application.remoteDirectory(target: String): RemoteDirectory {
    val directory = RemoteDirectory(target)
    monitor.subscribe(ApplicationStopped) { directory.close() }
    return directory
}

fun Application.restApi(
    resolve: (String) -> Actor?,
    publicRoutes: Route.() -> Unit = {},
    protectedRoutes: Route.() -> Unit,
) {
    configureHttp()
    configureSecurity(resolve)
    routing {
        route("/api/v1") {
            healthRoutes()
            publicRoutes()
            authenticate(AUTH_BEARER) { protectedRoutes() }
        }
    }
}
