package ru.otklik.server.common

import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(val code: String, val message: String, val details: List<ErrorDetail> = emptyList())
