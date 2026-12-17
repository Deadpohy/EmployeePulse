package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable

@Serializable
data class ReportDto(val authorId: Long, val body: String, val publishedAt: String)
