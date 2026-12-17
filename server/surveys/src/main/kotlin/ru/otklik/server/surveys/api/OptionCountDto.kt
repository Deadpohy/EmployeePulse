package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable

@Serializable
data class OptionCountDto(val option: String, val count: Int, val percent: Double)
