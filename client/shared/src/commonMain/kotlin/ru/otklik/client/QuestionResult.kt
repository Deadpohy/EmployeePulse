package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class QuestionResult(
    val text: String,
    val suppressed: Boolean,
    val answeredCount: Int?,
    val average: Double? = null,
    val enps: Enps? = null,
    val distribution: List<ValueCount>? = null,
    val options: List<OptionCount>? = null,
    val textAnswers: List<String>? = null,
)
