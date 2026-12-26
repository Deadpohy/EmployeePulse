package ru.otklik.server.mail.api

import kotlinx.serialization.Serializable
import ru.otklik.server.mail.service.Folder
import ru.otklik.server.mail.service.MessageKind

@Serializable
data class MessageDto(
    val id: Long,
    val threadId: Long,
    val kind: MessageKind,
    val from: CorrespondentDto,
    val to: List<CorrespondentDto>,
    val cc: List<CorrespondentDto>,
    val bcc: List<CorrespondentDto>,
    val subject: String,
    val body: String,
    val sentAt: String,
    val folder: Folder,
    val isRead: Boolean,
    val isStarred: Boolean,
    val replyToMessageId: Long?,
    val actionLink: String?,
)
