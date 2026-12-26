package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class Answer(
    val questionId: Long,
    val score: Int? = null,
    val selectedOptions: List<Int>? = null,
    val text: String? = null,
) {
    val empty get() = score == null && selectedOptions.isNullOrEmpty() && text.isNullOrBlank()
}
