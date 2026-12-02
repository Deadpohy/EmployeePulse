package ru.otklik.server.identity

import io.grpc.Server
import io.grpc.ServerBuilder
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import ru.otklik.server.common.AppConfig
import ru.otklik.server.common.restApi
import ru.otklik.server.common.serviceDatabase
import ru.otklik.server.identity.api.authRoutes
import ru.otklik.server.identity.api.identityRoutes
import ru.otklik.server.identity.rpc.DirectoryEndpoint
import java.time.Clock
import java.util.concurrent.TimeUnit

fun Application.module() {
    startIdentity(AppConfig.load(environment.config), Clock.systemUTC(), System.getenv("GRPC_PORT")?.toInt() ?: 9090)
}

fun Application.startIdentity(config: AppConfig, clock: Clock, grpcPort: Int): Server {
    val identity = IdentityServices(config, serviceDatabase(config.database), clock)
    with(config.bootstrap) {
        identity.bootstrap.ensureAdmin(adminEmail, adminPassword)
        if (seedDemoData) identity.bootstrap.seedDemoData(requireNotNull(demoPassword))
    }
    restApi(identity.auth::authenticate, { authRoutes(identity.auth) }) {
        identityRoutes(identity.org, identity.directory)
    }
    val server = ServerBuilder.forPort(grpcPort)
        .addService(DirectoryEndpoint(identity.directory, identity.auth))
        .build()
        .start()
    monitor.subscribe(ApplicationStopping) {
        if (!server.shutdown().awaitTermination(5, TimeUnit.SECONDS)) {
            server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS)
        }
    }
    return server
}
