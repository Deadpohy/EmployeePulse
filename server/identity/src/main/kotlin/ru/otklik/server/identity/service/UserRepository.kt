package ru.otklik.server.identity.service

import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import java.time.Instant

interface UserRepository {
    fun findById(id: Long): User?

    fun findByIds(ids: Collection<Long>): List<User>

    fun findByEmail(email: String): User?

    fun findByEmails(emails: Collection<String>): List<User>

    fun findCredentials(email: String): UserCredentials?

    fun search(query: String?, page: PageRequest): Page<User>

    fun findActive(departmentIds: Collection<Long>?): List<User>

    fun countActiveAdmins(): Long

    fun create(user: NewUser, passwordHash: String, createdAt: Instant): User

    fun update(user: User)
}
