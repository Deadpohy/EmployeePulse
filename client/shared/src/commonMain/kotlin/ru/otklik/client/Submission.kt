package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
internal data class Submission(val answers: List<Answer>)
