package ru.otklik.server.mail.service

import java.time.Instant

data class NewMessage(
    val kind: MessageKind,
    val senderId: Long?,
    val subject: String,
    val body: String,
    val threadId: Long?,
    val replyToId: Long?,
    val actionLink: String?,
    val sentAt: Instant,
)
