package ru.otklik.server.mail.service

import java.time.Instant

data class MailboxEntry(
    val id: Long,
    val ownerId: Long,
    val messageId: Long,
    val folder: Folder,
    val isRead: Boolean,
    val isStarred: Boolean,
    val trashedAt: Instant?,
)
