package ru.otklik.server.mail.service

data class SendMessageCommand(
    val to: List<String>,
    val cc: List<String>,
    val bcc: List<String>,
    val subject: String,
    val body: String,
    val replyToMessageId: Long?,
)
