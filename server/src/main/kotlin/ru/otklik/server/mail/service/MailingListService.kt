package ru.otklik.server.mail.service

import org.slf4j.LoggerFactory
import ru.otklik.server.common.Actor
import ru.otklik.server.common.Emails
import ru.otklik.server.common.Role
import ru.otklik.server.common.TransactionRunner
import ru.otklik.server.common.conflict
import ru.otklik.server.common.forbidden
import ru.otklik.server.common.invalidField
import ru.otklik.server.common.notFound
import ru.otklik.server.common.validate
import ru.otklik.server.identity.service.UserDirectory
import java.time.Clock

class MailingListService(
    private val tx: TransactionRunner,
    private val lists: MailingListRepository,
    private val directory: UserDirectory,
    private val mailDomain: String,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(MailingListService::class.java)

    fun listAll(): List<MailingList> = tx.inTransaction { lists.findAll() }.sortedBy { it.address }

    fun get(id: Long): MailingList = tx.inTransaction { lists.findById(id) } ?: throw listNotFound()

    fun create(actor: Actor, address: String, title: String, memberIds: Collection<Long>): MailingList {
        requireAdmin(actor)
        val normalized = Emails.normalize(address)
        validate {
            text(address, "address", max = 254)
            if (address.isNotBlank()) {
                rule(Emails.isValid(normalized), "address", "Некорректный адрес")
                rule(Emails.domainOf(normalized) == mailDomain, "address", "Адрес должен быть в домене @$mailDomain")
            }
            text(title, "title", max = 200)
            rule(memberIds.size <= MAX_MEMBERS, "memberIds", "Не больше $MAX_MEMBERS участников")
        }
        val list = tx.inTransaction {
            val takenByUser = directory.findByEmails(listOf(normalized)).isNotEmpty()
            if (takenByUser || lists.findByAddresses(listOf(normalized)).isNotEmpty()) {
                throw conflict("ADDRESS_TAKEN", "Адрес $normalized уже занят")
            }
            requireExistingUsers(memberIds)
            lists.create(normalized, title.trim(), memberIds.toSet(), clock.instant())
        }
        log.info("Создана рассылочная группа id={} {}, участников: {}", list.id, list.address, list.memberIds.size)
        return list
    }

    fun replaceMembers(actor: Actor, listId: Long, memberIds: Collection<Long>): MailingList {
        requireAdmin(actor)
        validate { rule(memberIds.size <= MAX_MEMBERS, "memberIds", "Не больше $MAX_MEMBERS участников") }
        return tx.inTransaction {
            val list = lists.findById(listId) ?: throw listNotFound()
            requireExistingUsers(memberIds)
            lists.replaceMembers(listId, memberIds.toSet())
            list.copy(memberIds = memberIds.toSet())
        }
    }

    private fun requireExistingUsers(ids: Collection<Long>) {
        val found = directory.findByIds(ids).map { it.id }.toSet()
        val missing = ids.toSet() - found
        if (missing.isNotEmpty()) {
            throw invalidField("memberIds", "Сотрудники не найдены: ${missing.sorted().joinToString()}")
        }
    }

    private fun requireAdmin(actor: Actor) {
        if (actor.role != Role.ADMIN) throw forbidden("ADMIN_ONLY", "Действие доступно только администратору")
    }

    private fun listNotFound() = notFound("MAILING_LIST_NOT_FOUND", "Рассылочная группа не найдена")

    private companion object {
        const val MAX_MEMBERS = 5_000
    }
}
