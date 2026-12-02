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

interface DepartmentRepository {
    fun findAll(): List<Department>

    fun findById(id: Long): Department?

    fun create(name: String, parentId: Long?, createdAt: Instant): Department

    fun update(department: Department)

    fun clearHead(userId: Long)
}

interface PasswordHasher {
    fun hash(password: String): String

    fun matches(password: String, encodedHash: String): Boolean
}

data class IssuedToken(val value: String, val expiresAt: Instant)

interface TokenService {
    fun issue(userId: Long): IssuedToken

    fun verify(token: String): Long?
}
