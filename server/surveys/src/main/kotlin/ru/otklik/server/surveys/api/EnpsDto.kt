package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable

@Serializable
data class EnpsDto(val score: Int, val promoters: Int, val passives: Int, val detractors: Int)
