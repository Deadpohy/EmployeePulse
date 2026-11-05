package ru.otklik.server.mail.api

import kotlinx.serialization.Serializable
import ru.otklik.server.mail.service.Correspondent
import ru.otklik.server.mail.service.Folder
import ru.otklik.server.mail.service.FolderCounter
import ru.otklik.server.mail.service.MailingList
import ru.otklik.server.mail.service.MessageDetails
import ru.otklik.server.mail.service.MessageKind
import ru.otklik.server.mail.service.MessageSummary

@Serializable
data class SendMessageRequest(
    val to: List<String> = emptyList(),
    val cc: List<String> = emptyList(),
    val bcc: List<String> = emptyList(),
    val subject: String = "",
    val body: String = "",
    val replyToMessageId: Long? = null,
)

@Serializable
data class UpdateMessageRequest(
    val isRead: Boolean? = null,
    val isStarred: Boolean? = null,
    val folder: Folder? = null,
)

@Serializable
data class CorrespondentDto(val userId: Long?, val email: String?, val name: String)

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

@Serializable
data class FolderDto(val folder: Folder, val total: Long, val unread: Long)

@Serializable
data class MailingListDto(val id: Long, val address: String, val title: String, val memberIds: List<Long>)

@Serializable
data class CreateMailingListRequest(val address: String, val title: String, val memberIds: List<Long> = emptyList())

@Serializable
data class ReplaceMembersRequest(val memberIds: List<Long>)

fun Correspondent.toDto() = CorrespondentDto(userId, email, name)

fun MessageSummary.toDto() = MessageSummaryDto(
    id = messageId,
    threadId = threadId,
    kind = kind,
    from = from.toDto(),
    subject = subject,
    preview = preview,
    sentAt = sentAt.toString(),
    folder = folder,
    isRead = isRead,
    isStarred = isStarred,
)

fun MessageDetails.toDto() = MessageDto(
    id = summary.messageId,
    threadId = summary.threadId,
    kind = summary.kind,
    from = summary.from.toDto(),
    to = to.map { it.toDto() },
    cc = cc.map { it.toDto() },
    bcc = bcc.map { it.toDto() },
    subject = summary.subject,
    body = body,
    sentAt = summary.sentAt.toString(),
    folder = summary.folder,
    isRead = summary.isRead,
    isStarred = summary.isStarred,
    replyToMessageId = replyToMessageId,
    actionLink = actionLink,
)

fun FolderCounter.toDto() = FolderDto(folder, total, unread)

fun MailingList.toDto() = MailingListDto(id, address, title, memberIds.sorted())
