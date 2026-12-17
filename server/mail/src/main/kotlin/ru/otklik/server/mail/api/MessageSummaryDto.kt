package ru.otklik.server.mail.api

import kotlinx.serialization.Serializable
import ru.otklik.server.mail.service.Folder
import ru.otklik.server.mail.service.MessageKind

@Serializable
data class MessageSummaryDto(
    val id: Long,
    val threadId: Long,
    val kind: MessageKind,
    val from: CorrespondentDto,
    val subject: String,
    val preview: String,
    val sentAt: String,
    val folder: Folder,
    val isRead: Boolean,
    val isStarred: Boolean,
)
