package ru.otklik.server.identity.api

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.bearer
import ru.otklik.server.common.Actor
import ru.otklik.server.common.AuthPrincipal
import ru.otklik.server.common.io

const val AUTH_BEARER = "bearer"

fun Application.configureSecurity(resolve: (String) -> Actor?) {
    install(Authentication) {
        bearer(AUTH_BEARER) {
            realm = "otklik"
            authenticate { credential ->
                io { resolve(credential.token) }?.let { AuthPrincipal(it) }
            }
        }
    }
}
