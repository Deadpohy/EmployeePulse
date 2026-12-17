package ru.otklik.server.identity.api

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(val email: String, val password: String)
