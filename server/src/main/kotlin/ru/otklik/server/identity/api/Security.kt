package ru.otklik.server.identity.api

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.bearer
import ru.otklik.server.common.AuthPrincipal
import ru.otklik.server.common.io
import ru.otklik.server.identity.service.AuthService

const val AUTH_BEARER = "bearer"

fun Application.configureSecurity(authService: AuthService) {
    install(Authentication) {
        bearer(AUTH_BEARER) {
            realm = "otklik"
            authenticate { credential ->
                io { authService.authenticate(credential.token) }?.let { AuthPrincipal(it) }
            }
        }
    }
}
