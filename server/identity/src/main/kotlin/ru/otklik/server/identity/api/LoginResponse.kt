package ru.otklik.server.identity.api

import kotlinx.serialization.Serializable

@Serializable
data class LoginResponse(val accessToken: String, val tokenType: String, val expiresAt: String, val user: UserDto)
