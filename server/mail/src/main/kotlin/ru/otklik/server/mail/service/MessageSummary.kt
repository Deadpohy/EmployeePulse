package ru.otklik.server.mail.service

import java.time.Instant

data class MessageSummary(
    val messageId: Long,
    val threadId: Long,
    val kind: MessageKind,
    val from: Correspondent,
    val subject: String,
    val preview: String,
    val sentAt: Instant,
    val folder: Folder,
    val isRead: Boolean,
    val isStarred: Boolean,
)
