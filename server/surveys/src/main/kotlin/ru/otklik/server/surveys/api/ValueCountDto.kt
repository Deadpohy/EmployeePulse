package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable

@Serializable
data class ValueCountDto(val value: Int, val count: Int)
