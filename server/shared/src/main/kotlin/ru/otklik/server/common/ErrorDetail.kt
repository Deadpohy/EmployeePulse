package ru.otklik.server.common

import kotlinx.serialization.Serializable

@Serializable
data class ErrorDetail(val field: String, val message: String)
