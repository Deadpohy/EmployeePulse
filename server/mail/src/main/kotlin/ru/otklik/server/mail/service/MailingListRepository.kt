package ru.otklik.server.mail.service

import java.time.Instant

interface MailingListRepository {
    fun findAll(): List<MailingList>

    fun findById(id: Long): MailingList?

    fun findByIds(ids: Collection<Long>): List<MailingList>

    fun findByAddresses(addresses: Collection<String>): List<MailingList>

    fun create(address: String, title: String, memberIds: Set<Long>, createdAt: Instant): MailingList

    fun replaceMembers(listId: Long, memberIds: Set<Long>)
}
