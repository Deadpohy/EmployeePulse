package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class OutgoingMail(
    val to: List<String>,
    val cc: List<String>,
    val bcc: List<String>,
    val subject: String,
    val body: String,
    val replyToMessageId: Long?,
)
