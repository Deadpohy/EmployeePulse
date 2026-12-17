package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable

@Serializable
data class ParticipationDto(val invited: Long, val responded: Long, val responseRate: Double)
