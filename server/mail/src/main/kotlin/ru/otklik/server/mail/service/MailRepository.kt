package ru.otklik.server.mail.service

import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import java.time.Instant

interface MailRepository {
    fun insertMessage(message: NewMessage): Long

    fun insertRecipients(messageId: Long, recipients: List<Recipient>)

    fun insertEntries(messageId: Long, entries: List<NewMailboxEntry>, createdAt: Instant)

    fun findMessage(id: Long): Message?

    fun findRecipients(messageId: Long): List<Recipient>

    fun findEntry(ownerId: Long, messageId: Long): MailboxEntry?

    fun listFolder(ownerId: Long, folder: Folder, page: PageRequest): Page<MailboxItem>

    fun countByFolder(ownerId: Long): List<FolderCounter>

    fun findThread(ownerId: Long, rootMessageId: Long): List<MailboxItem>

    fun updateEntry(entry: MailboxEntry)

    fun deleteEntry(entryId: Long)

    fun purgeTrash(trashedBefore: Instant): Int
}
