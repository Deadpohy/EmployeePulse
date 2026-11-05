package ru.otklik.server.mail.service

import org.slf4j.LoggerFactory
import ru.otklik.server.common.TransactionRunner
import java.time.Clock

class SystemMailer(
    private val tx: TransactionRunner,
    private val mail: MailRepository,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(SystemMailer::class.java)

    fun send(recipientIds: Collection<Long>, subject: String, body: String, actionLink: String? = null): Long? {
        val recipients = recipientIds.toSet()
        if (recipients.isEmpty()) return null

        val messageId = tx.inTransaction {
            val now = clock.instant()
            val id = mail.insertMessage(
                NewMessage(
                    kind = MessageKind.SYSTEM,
                    senderId = null,
                    subject = subject,
                    body = body,
                    threadId = null,
                    replyToId = null,
                    actionLink = actionLink,
                    sentAt = now,
                ),
            )
            mail.insertRecipients(id, recipients.map { Recipient(it, RecipientType.BCC, viaListId = null) })
            mail.insertEntries(id, recipients.map { NewMailboxEntry(it, Folder.INBOX, isRead = false) }, now)
            id
        }
        log.info("Системное письмо id={} «{}», получателей: {}", messageId, subject, recipients.size)
        return messageId
    }
}
