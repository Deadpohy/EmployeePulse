package ru.otklik.server.mail.service

data class MessageDetails(
    val summary: MessageSummary,
    val body: String,
    val to: List<Correspondent>,
    val cc: List<Correspondent>,
    val bcc: List<Correspondent>,
    val actionLink: String?,
    val replyToMessageId: Long?,
)
