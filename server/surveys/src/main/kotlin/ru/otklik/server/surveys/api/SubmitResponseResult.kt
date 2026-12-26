package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable
import ru.otklik.server.surveys.service.SubmitOutcome

@Serializable
data class SubmitResponseResult(val status: SubmitOutcome)
