package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
internal data class LoginRequest(val email: String, val password: String)
