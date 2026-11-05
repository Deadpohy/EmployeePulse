package ru.otklik.server.mail.infra

import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import ru.otklik.server.common.toDbTime
import ru.otklik.server.mail.service.Folder
import ru.otklik.server.mail.service.FolderCounter
import ru.otklik.server.mail.service.MailRepository
import ru.otklik.server.mail.service.MailboxEntry
import ru.otklik.server.mail.service.MailboxItem
import ru.otklik.server.mail.service.Message
import ru.otklik.server.mail.service.NewMailboxEntry
import ru.otklik.server.mail.service.NewMessage
import ru.otklik.server.mail.service.Recipient
import java.time.Instant

class ExposedMailRepository : MailRepository {
    private val entriesWithMessages = MailboxEntriesTable.join(
        MessagesTable,
        JoinType.INNER,
        onColumn = MailboxEntriesTable.messageId,
        otherColumn = MessagesTable.id,
    )

    override fun insertMessage(message: NewMessage): Long =
        MessagesTable.insert {
            it[MessagesTable.kind] = message.kind
            it[MessagesTable.senderId] = message.senderId
            it[MessagesTable.subject] = message.subject
            it[MessagesTable.body] = message.body
            it[MessagesTable.threadId] = message.threadId
            it[MessagesTable.replyToId] = message.replyToId
            it[MessagesTable.actionLink] = message.actionLink
            it[MessagesTable.createdAt] = message.sentAt.toDbTime()
            it[MessagesTable.sentAt] = message.sentAt.toDbTime()
        }[MessagesTable.id]

    override fun insertRecipients(messageId: Long, recipients: List<Recipient>) {
        MessageRecipientsTable.batchInsert(recipients, shouldReturnGeneratedValues = false) { recipient ->
            this[MessageRecipientsTable.messageId] = messageId
            this[MessageRecipientsTable.userId] = recipient.userId
            this[MessageRecipientsTable.type] = recipient.type
            this[MessageRecipientsTable.viaMailingListId] = recipient.viaListId
        }
    }

    override fun insertEntries(messageId: Long, entries: List<NewMailboxEntry>, createdAt: Instant) {
        MailboxEntriesTable.batchInsert(entries, shouldReturnGeneratedValues = false) { entry ->
            this[MailboxEntriesTable.ownerId] = entry.ownerId
            this[MailboxEntriesTable.messageId] = messageId
            this[MailboxEntriesTable.folder] = entry.folder
            this[MailboxEntriesTable.isRead] = entry.isRead
            this[MailboxEntriesTable.isStarred] = false
            this[MailboxEntriesTable.trashedAt] = null
            this[MailboxEntriesTable.createdAt] = createdAt.toDbTime()
        }
    }

    override fun findMessage(id: Long): Message? =
        MessagesTable.selectAll().where { MessagesTable.id eq id }.singleOrNull()?.toMessage()

    override fun findRecipients(messageId: Long): List<Recipient> =
        MessageRecipientsTable.selectAll()
            .where { MessageRecipientsTable.messageId eq messageId }
            .map {
                Recipient(
                    userId = it[MessageRecipientsTable.userId],
                    type = it[MessageRecipientsTable.type],
                    viaListId = it[MessageRecipientsTable.viaMailingListId],
                )
            }

    override fun findEntry(ownerId: Long, messageId: Long): MailboxEntry? =
        MailboxEntriesTable.selectAll()
            .where { (MailboxEntriesTable.ownerId eq ownerId) and (MailboxEntriesTable.messageId eq messageId) }
            .singleOrNull()
            ?.toEntry()

    override fun listFolder(ownerId: Long, folder: Folder, page: PageRequest): Page<MailboxItem> {
        val condition = (MailboxEntriesTable.ownerId eq ownerId) and (MailboxEntriesTable.folder eq folder)
        val total = MailboxEntriesTable.selectAll().where(condition).count()
        val items = entriesWithMessages.selectAll()
            .where(condition)
            .orderBy(MessagesTable.sentAt to SortOrder.DESC, MessagesTable.id to SortOrder.DESC)
            .limit(page.limit)
            .offset(page.offset)
            .map { MailboxItem(it.toEntry(), it.toMessage()) }
        return Page(items, total, page.limit, page.offset)
    }

    override fun countByFolder(ownerId: Long): List<FolderCounter> {
        val count = MailboxEntriesTable.id.count()
        val rows = MailboxEntriesTable
            .select(MailboxEntriesTable.folder, MailboxEntriesTable.isRead, count)
            .where { MailboxEntriesTable.ownerId eq ownerId }
            .groupBy(MailboxEntriesTable.folder, MailboxEntriesTable.isRead)
            .map { Triple(it[MailboxEntriesTable.folder], it[MailboxEntriesTable.isRead], it[count]) }
        return rows.groupBy { it.first }.map { (folder, groups) ->
            FolderCounter(
                folder = folder,
                total = groups.sumOf { it.third },
                unread = groups.filter { !it.second }.sumOf { it.third },
            )
        }
    }

    override fun findThread(ownerId: Long, rootMessageId: Long): List<MailboxItem> =
        entriesWithMessages.selectAll()
            .where {
                (MailboxEntriesTable.ownerId eq ownerId) and
                    ((MessagesTable.id eq rootMessageId) or (MessagesTable.threadId eq rootMessageId))
            }
            .orderBy(MessagesTable.sentAt to SortOrder.ASC, MessagesTable.id to SortOrder.ASC)
            .map { MailboxItem(it.toEntry(), it.toMessage()) }

    override fun updateEntry(entry: MailboxEntry) {
        MailboxEntriesTable.update({ MailboxEntriesTable.id eq entry.id }) {
            it[MailboxEntriesTable.folder] = entry.folder
            it[MailboxEntriesTable.isRead] = entry.isRead
            it[MailboxEntriesTable.isStarred] = entry.isStarred
            it[MailboxEntriesTable.trashedAt] = entry.trashedAt?.toDbTime()
        }
    }

    override fun deleteEntry(entryId: Long) {
        MailboxEntriesTable.deleteWhere { MailboxEntriesTable.id eq entryId }
    }

    override fun purgeTrash(trashedBefore: Instant): Int =
        MailboxEntriesTable.deleteWhere {
            (MailboxEntriesTable.folder eq Folder.TRASH) and (MailboxEntriesTable.trashedAt less trashedBefore.toDbTime())
        }

    private fun ResultRow.toEntry() = MailboxEntry(
        id = this[MailboxEntriesTable.id],
        ownerId = this[MailboxEntriesTable.ownerId],
        messageId = this[MailboxEntriesTable.messageId],
        folder = this[MailboxEntriesTable.folder],
        isRead = this[MailboxEntriesTable.isRead],
        isStarred = this[MailboxEntriesTable.isStarred],
        trashedAt = this[MailboxEntriesTable.trashedAt]?.toInstant(),
    )

    private fun ResultRow.toMessage() = Message(
        id = this[MessagesTable.id],
        kind = this[MessagesTable.kind],
        senderId = this[MessagesTable.senderId],
        subject = this[MessagesTable.subject],
        body = this[MessagesTable.body],
        threadId = this[MessagesTable.threadId],
        replyToId = this[MessagesTable.replyToId],
        actionLink = this[MessagesTable.actionLink],
        sentAt = this[MessagesTable.sentAt].toInstant(),
    )
}
