package ru.otklik.server.identity.api

import kotlinx.serialization.Serializable

@Serializable
data class AssignHeadRequest(val userId: Long)
