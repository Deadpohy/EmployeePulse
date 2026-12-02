package ru.otklik.server.mail.service

import org.slf4j.LoggerFactory
import ru.otklik.server.common.Actor
import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import ru.otklik.server.common.TransactionRunner
import ru.otklik.server.common.conflict
import ru.otklik.server.common.invalidField
import ru.otklik.server.common.notFound
import ru.otklik.server.common.validate
import ru.otklik.server.identity.service.User
import ru.otklik.server.identity.service.UserDirectory
import java.time.Clock
import java.time.Duration

class MailService(
    private val tx: TransactionRunner,
    private val mail: MailRepository,
    private val lists: MailingListRepository,
    private val directory: UserDirectory,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(MailService::class.java)

    fun send(actor: Actor, command: SendMessageCommand): MessageDetails {
        validate {
            text(command.subject, "subject", max = 500, required = false)
            text(command.body, "body", max = MAX_BODY_LENGTH, required = false)
            rule(
                command.subject.isNotBlank() || command.body.isNotBlank(),
                "body",
                "Письмо не может быть пустым: заполните тему или текст",
            )
            rule(
                command.to.size + command.cc.size + command.bcc.size <= MAX_ADDRESSES,
                "to",
                "Не больше $MAX_ADDRESSES адресов в одном письме",
            )
        }

        val (details, recipientCount) = tx.inTransaction {
            val parent = command.replyToMessageId?.let { findReplyParent(actor, it) }
            val recipients = resolveRecipients(actor, command)
            val now = clock.instant()

            val messageId = mail.insertMessage(
                NewMessage(
                    kind = MessageKind.REGULAR,
                    senderId = actor.userId,
                    subject = command.subject.trim(),
                    body = command.body,
                    threadId = parent?.threadRootId,
                    replyToId = parent?.id,
                    actionLink = null,
                    sentAt = now,
                ),
            )
            mail.insertRecipients(messageId, recipients)
            val entries = listOf(NewMailboxEntry(actor.userId, Folder.SENT, isRead = true)) +
                recipients.map { NewMailboxEntry(it.userId, Folder.INBOX, isRead = false) }
            mail.insertEntries(messageId, entries, now)

            loadDetails(actor.userId, messageId) to recipients.size
        }
        log.info(
            "Письмо id={} отправлено пользователем id={}, получателей: {}",
            details.summary.messageId,
            actor.userId,
            recipientCount,
        )
        return details
    }

    fun folders(actor: Actor): List<FolderCounter> {
        val counters = tx.inTransaction { mail.countByFolder(actor.userId) }.associateBy { it.folder }
        return Folder.entries.map { counters[it] ?: FolderCounter(it, total = 0, unread = 0) }
    }

    fun listFolder(actor: Actor, folder: Folder, page: PageRequest): Page<MessageSummary> = tx.inTransaction {
        val items = mail.listFolder(actor.userId, folder, page)
        val senders = directory.findByIds(items.items.mapNotNull { it.message.senderId }.toSet()).associateBy { it.id }
        items.map { summarize(it.entry, it.message, senders) }
    }

    fun open(actor: Actor, messageId: Long): MessageDetails = tx.inTransaction {
        val entry = mail.findEntry(actor.userId, messageId) ?: throw messageNotFound()
        if (!entry.isRead) mail.updateEntry(entry.copy(isRead = true))
        loadDetails(actor.userId, messageId)
    }

    fun thread(actor: Actor, messageId: Long): List<MessageDetails> = tx.inTransaction {
        mail.findEntry(actor.userId, messageId) ?: throw messageNotFound()
        val message = mail.findMessage(messageId) ?: throw messageNotFound()
        mail.findThread(actor.userId, message.threadRootId).map { loadDetails(actor.userId, it.message.id) }
    }

    fun update(actor: Actor, messageId: Long, command: UpdateEntryCommand): MessageSummary = tx.inTransaction {
        val entry = mail.findEntry(actor.userId, messageId) ?: throw messageNotFound()
        val message = mail.findMessage(messageId) ?: throw messageNotFound()

        var updated = entry.copy(
            isRead = command.isRead ?: entry.isRead,
            isStarred = command.isStarred ?: entry.isStarred,
        )
        val target = command.folder
        if (target != null && target != entry.folder) {
            if (!FolderRules.canMove(message.senderId == actor.userId, target)) {
                throw conflict("FOLDER_NOT_ALLOWED", "Это письмо нельзя переместить в папку $target")
            }
            updated = updated.copy(folder = target, trashedAt = if (target == Folder.TRASH) clock.instant() else null)
        }
        mail.updateEntry(updated)

        val senders = directory.findByIds(listOfNotNull(message.senderId)).associateBy { it.id }
        summarize(updated, message, senders)
    }

    fun deleteForever(actor: Actor, messageId: Long) {
        tx.inTransaction {
            val entry = mail.findEntry(actor.userId, messageId) ?: throw messageNotFound()
            if (entry.folder != Folder.TRASH) {
                throw conflict("NOT_IN_TRASH", "Удалить навсегда можно только письмо из корзины")
            }
            mail.deleteEntry(entry.id)
        }
    }

    fun purgeExpiredTrash(): Int {
        val threshold = clock.instant().minus(Duration.ofDays(FolderRules.TRASH_RETENTION_DAYS))
        return tx.inTransaction { mail.purgeTrash(threshold) }
    }

    private fun findReplyParent(actor: Actor, messageId: Long): Message {
        mail.findEntry(actor.userId, messageId) ?: throw invalidField("replyToMessageId", "Письмо не найдено")
        val parent = mail.findMessage(messageId) ?: throw invalidField("replyToMessageId", "Письмо не найдено")
        if (parent.kind == MessageKind.SYSTEM) {
            throw conflict("SYSTEM_MESSAGE_REPLY", "На системные письма нельзя ответить")
        }
        return parent
    }

    private fun resolveRecipients(actor: Actor, command: SendMessageCommand): List<Recipient> {
        val addresses = (command.to + command.cc + command.bcc).map { RecipientResolver.normalizeAddress(it) }.toSet()
        val mailboxes = directory.findByEmails(addresses).associate {
            it.email to
                KnownMailbox(it.id, it.email, it.isActive)
        }
        val mailingLists = lists.findByAddresses(addresses - mailboxes.keys).associateBy { it.address }
        val listMemberIds = mailingLists.values.flatMap { it.memberIds }.toSet()
        val activeMembers = directory.findByIds(listMemberIds).filter { it.isActive }.map { it.id }.toSet()
        return RecipientResolver.resolve(
            addresses = AddressedRecipients(command.to, command.cc, command.bcc),
            senderId = actor.userId,
            mailboxes = mailboxes,
            lists = mailingLists,
            activeUserIds = activeMembers,
        )
    }

    private fun loadDetails(ownerId: Long, messageId: Long): MessageDetails {
        val entry = mail.findEntry(ownerId, messageId) ?: throw messageNotFound()
        val message = mail.findMessage(messageId) ?: throw messageNotFound()
        val recipients = if (message.kind == MessageKind.SYSTEM) emptyList() else mail.findRecipients(messageId)
        val people = directory.findByIds(
            recipients.map {
                it.userId
            } + listOfNotNull(message.senderId),
        ).associateBy { it.id }
        val viaLists = lists.findByIds(recipients.mapNotNull { it.viaListId }.toSet()).associateBy { it.id }

        fun visible(type: RecipientType): List<Correspondent> {
            val ofType = recipients.filter { it.type == type }
            val direct = ofType.filter { it.viaListId == null }.map { people[it.userId].toCorrespondent(it.userId) }
            val groups = ofType.mapNotNull { it.viaListId }.distinct().mapNotNull { viaLists[it] }
                .map { Correspondent(userId = null, email = it.address, name = it.title) }
            return direct + groups
        }

        return MessageDetails(
            summary = summarize(entry, message, people),
            body = message.body,
            to = visible(RecipientType.TO),
            cc = visible(RecipientType.CC),
            bcc = if (message.senderId == ownerId) visible(RecipientType.BCC) else emptyList(),
            actionLink = message.actionLink,
            replyToMessageId = message.replyToId,
        )
    }

    private fun summarize(entry: MailboxEntry, message: Message, people: Map<Long, User>): MessageSummary {
        val from = when (val senderId = message.senderId) {
            null -> SYSTEM_SENDER
            else -> people[senderId].toCorrespondent(senderId)
        }
        return MessageSummary(
            messageId = message.id,
            threadId = message.threadRootId,
            kind = message.kind,
            from = from,
            subject = message.subject,
            preview = message.body.replace(WHITESPACE, " ").trim().take(PREVIEW_LENGTH),
            sentAt = message.sentAt,
            folder = entry.folder,
            isRead = entry.isRead,
            isStarred = entry.isStarred,
        )
    }

    private fun User?.toCorrespondent(userId: Long) = if (this ==
        null
    ) {
        Correspondent(userId, null, "Неизвестный сотрудник")
    } else {
        Correspondent(userId, email, fullName)
    }

    private fun messageNotFound() = notFound("MESSAGE_NOT_FOUND", "Письмо не найдено")

    private companion object {
        const val MAX_ADDRESSES = 200
        const val MAX_BODY_LENGTH = 50_000
        const val PREVIEW_LENGTH = 140
        val WHITESPACE = Regex("\\s+")
        val SYSTEM_SENDER = Correspondent(userId = null, email = null, name = "Отклик")
    }
}
