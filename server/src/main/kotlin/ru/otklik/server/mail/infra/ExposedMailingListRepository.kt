package ru.otklik.server.mail.infra

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import ru.otklik.server.common.conflict
import ru.otklik.server.common.onUniqueViolation
import ru.otklik.server.common.toDbTime
import ru.otklik.server.mail.service.MailingList
import ru.otklik.server.mail.service.MailingListRepository
import java.time.Instant

class ExposedMailingListRepository : MailingListRepository {
    override fun findAll(): List<MailingList> = withMembers(MailingListsTable.selectAll().toList())

    override fun findById(id: Long): MailingList? =
        withMembers(MailingListsTable.selectAll().where { MailingListsTable.id eq id }.toList()).singleOrNull()

    override fun findByIds(ids: Collection<Long>): List<MailingList> =
        if (ids.isEmpty()) {
            emptyList()
        } else {
            withMembers(MailingListsTable.selectAll().where { MailingListsTable.id inList ids }.toList())
        }

    override fun findByAddresses(addresses: Collection<String>): List<MailingList> =
        if (addresses.isEmpty()) {
            emptyList()
        } else {
            withMembers(MailingListsTable.selectAll().where { MailingListsTable.address inList addresses }.toList())
        }

    override fun create(address: String, title: String, memberIds: Set<Long>, createdAt: Instant): MailingList {
        val id = onUniqueViolation("uq_mailing_lists__address", { conflict("ADDRESS_TAKEN", "Адрес $address уже занят") }) {
            MailingListsTable.insert {
                it[MailingListsTable.address] = address
                it[MailingListsTable.title] = title
                it[MailingListsTable.createdAt] = createdAt.toDbTime()
            }[MailingListsTable.id]
        }
        insertMembers(id, memberIds)
        return MailingList(id, address, title, memberIds)
    }

    override fun replaceMembers(listId: Long, memberIds: Set<Long>) {
        MailingListMembersTable.deleteWhere { MailingListMembersTable.mailingListId eq listId }
        insertMembers(listId, memberIds)
    }

    private fun insertMembers(listId: Long, memberIds: Set<Long>) {
        MailingListMembersTable.batchInsert(memberIds, shouldReturnGeneratedValues = false) { userId ->
            this[MailingListMembersTable.mailingListId] = listId
            this[MailingListMembersTable.userId] = userId
        }
    }

    private fun withMembers(rows: List<ResultRow>): List<MailingList> {
        if (rows.isEmpty()) return emptyList()
        val ids = rows.map { it[MailingListsTable.id] }
        val members = MailingListMembersTable.selectAll()
            .where { MailingListMembersTable.mailingListId inList ids }
            .toList()
            .groupBy({ it[MailingListMembersTable.mailingListId] }, { it[MailingListMembersTable.userId] })
        return rows.map {
            val id = it[MailingListsTable.id]
            MailingList(
                id = id,
                address = it[MailingListsTable.address],
                title = it[MailingListsTable.title],
                memberIds = members[id].orEmpty().toSet(),
            )
        }
    }
}
