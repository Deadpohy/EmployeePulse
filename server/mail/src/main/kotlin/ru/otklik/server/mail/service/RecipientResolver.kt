package ru.otklik.server.mail.service

import ru.otklik.server.common.FieldError
import ru.otklik.server.common.invalidField
import ru.otklik.server.common.validationFailed

data class AddressedRecipients(val to: List<String>, val cc: List<String>, val bcc: List<String>)

data class KnownMailbox(val userId: Long, val email: String, val active: Boolean)

object RecipientResolver {
    fun resolve(
        addresses: AddressedRecipients,
        senderId: Long,
        mailboxes: Map<String, KnownMailbox>,
        lists: Map<String, MailingList>,
        activeUserIds: Set<Long>,
    ): List<Recipient> {
        val errors = mutableListOf<FieldError>()
        val recipients = linkedMapOf<Long, Recipient>()

        fun add(userId: Long, type: RecipientType, viaListId: Long?) {
            if (userId == senderId) return
            val existing = recipients[userId]
            if (existing == null || type.ordinal < existing.type.ordinal) {
                recipients[userId] = Recipient(userId, type, viaListId)
            }
        }

        val groups = listOf(
            Triple("to", RecipientType.TO, addresses.to),
            Triple("cc", RecipientType.CC, addresses.cc),
            Triple("bcc", RecipientType.BCC, addresses.bcc),
        )
        for ((field, type, raw) in groups) {
            raw.forEachIndexed { index, value ->
                val address = normalizeAddress(value)
                val mailbox = mailboxes[address]
                val list = lists[address]
                when {
                    mailbox != null && !mailbox.active ->
                        errors +=
                            FieldError("$field[$index]", "Сотрудник $address заблокирован, письмо не будет доставлено")
                    mailbox != null -> add(mailbox.userId, type, viaListId = null)
                    list != null -> list.memberIds.filter { it in activeUserIds }.forEach { add(it, type, list.id) }
                    else -> errors += FieldError("$field[$index]", "Адрес $address не найден")
                }
            }
        }

        if (errors.isNotEmpty()) throw validationFailed(errors)
        if (recipients.isEmpty()) throw invalidField("to", "Укажите хотя бы одного получателя, кроме себя")
        return recipients.values.toList()
    }

    fun normalizeAddress(raw: String): String = raw.trim().lowercase()
}
