package ru.otklik.server.mail.api

import ru.otklik.server.mail.service.Correspondent
import ru.otklik.server.mail.service.FolderCounter
import ru.otklik.server.mail.service.MailingList
import ru.otklik.server.mail.service.MessageDetails
import ru.otklik.server.mail.service.MessageSummary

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
