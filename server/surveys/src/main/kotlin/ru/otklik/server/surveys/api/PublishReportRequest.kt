package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable

@Serializable
data class PublishReportRequest(val body: String)
