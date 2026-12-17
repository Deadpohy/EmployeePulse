package ru.otklik.server.common

import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(val status: String)
