package ru.otklik.server.mail.service

import java.time.Instant

data class Correspondent(val userId: Long?, val email: String?, val name: String)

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

data class MessageDetails(
    val summary: MessageSummary,
    val body: String,
    val to: List<Correspondent>,
    val cc: List<Correspondent>,
    val bcc: List<Correspondent>,
    val actionLink: String?,
    val replyToMessageId: Long?,
)

data class SendMessageCommand(
    val to: List<String>,
    val cc: List<String>,
    val bcc: List<String>,
    val subject: String,
    val body: String,
    val replyToMessageId: Long?,
)

data class UpdateEntryCommand(
    val isRead: Boolean? = null,
    val isStarred: Boolean? = null,
    val folder: Folder? = null,
)

enum class Folder { INBOX, SENT, ARCHIVE, TRASH }

enum class MessageKind { REGULAR, SYSTEM }

enum class RecipientType { TO, CC, BCC }

data class Message(
    val id: Long,
    val kind: MessageKind,
    val senderId: Long?,
    val subject: String,
    val body: String,
    val threadId: Long?,
    val replyToId: Long?,
    val actionLink: String?,
    val sentAt: Instant,
) {
    val threadRootId: Long get() = threadId ?: id
}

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

data class Recipient(val userId: Long, val type: RecipientType, val viaListId: Long?)

data class MailboxEntry(
    val id: Long,
    val ownerId: Long,
    val messageId: Long,
    val folder: Folder,
    val isRead: Boolean,
    val isStarred: Boolean,
    val trashedAt: Instant?,
)

data class NewMailboxEntry(val ownerId: Long, val folder: Folder, val isRead: Boolean)

data class MailboxItem(val entry: MailboxEntry, val message: Message)

data class FolderCounter(val folder: Folder, val total: Long, val unread: Long)

data class MailingList(
    val id: Long,
    val address: String,
    val title: String,
    val memberIds: Set<Long>,
)

object FolderRules {
    fun canMove(isOutgoing: Boolean, target: Folder): Boolean = when (target) {
        Folder.INBOX -> !isOutgoing
        Folder.SENT -> isOutgoing
        Folder.ARCHIVE, Folder.TRASH -> true
    }

    const val TRASH_RETENTION_DAYS = 30L
}
