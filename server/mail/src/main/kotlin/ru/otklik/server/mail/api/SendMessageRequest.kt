package ru.otklik.server.mail.api

import kotlinx.serialization.Serializable

@Serializable
data class SendMessageRequest(
    val to: List<String> = emptyList(),
    val cc: List<String> = emptyList(),
    val bcc: List<String> = emptyList(),
    val subject: String = "",
    val body: String = "",
    val replyToMessageId: Long? = null,
)
