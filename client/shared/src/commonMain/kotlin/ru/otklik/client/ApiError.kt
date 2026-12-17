package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
internal data class ApiError(val code: String, val message: String, val details: List<Detail> = emptyList())
