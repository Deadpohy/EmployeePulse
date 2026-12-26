package ru.otklik.server.surveys.api

import kotlinx.serialization.Serializable

@Serializable
data class SubmitResponseRequest(val answers: List<AnswerDto>)
