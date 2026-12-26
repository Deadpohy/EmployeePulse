package ru.otklik.server.identity.infra

import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import ru.otklik.server.common.Role
import ru.otklik.server.common.conflict
import ru.otklik.server.common.onUniqueViolation
import ru.otklik.server.common.toDbTime
import ru.otklik.server.identity.service.NewUser
import ru.otklik.server.identity.service.User
import ru.otklik.server.identity.service.UserCredentials
import ru.otklik.server.identity.service.UserRepository
import ru.otklik.server.identity.service.UserStatus
import java.time.Instant

class ExposedUserRepository : UserRepository {
    override fun findById(id: Long): User? =
        UsersTable.selectAll().where { UsersTable.id eq id }.singleOrNull()?.toUser()

    override fun findByIds(ids: Collection<Long>): List<User> = if (ids.isEmpty()) {
        emptyList()
    } else {
        UsersTable.selectAll().where {
            UsersTable.id inList ids
        }.map { it.toUser() }
    }

    override fun findByEmail(email: String): User? =
        UsersTable.selectAll().where { UsersTable.email eq email }.singleOrNull()?.toUser()

    override fun findByEmails(emails: Collection<String>): List<User> = if (emails.isEmpty()) {
        emptyList()
    } else {
        UsersTable.selectAll().where {
            UsersTable.email inList emails
        }.map { it.toUser() }
    }

    override fun findCredentials(email: String): UserCredentials? =
        UsersTable.selectAll().where { UsersTable.email eq email }.singleOrNull()
            ?.let { UserCredentials(it.toUser(), it[UsersTable.passwordHash]) }

    override fun search(query: String?, page: PageRequest): Page<User> {
        val text = query?.trim()?.lowercase().orEmpty()
        val condition: Op<Boolean> = if (text.isEmpty()) {
            Op.TRUE
        } else {
            (UsersTable.email like "%$text%") or (UsersTable.fullName.lowerCase() like "%$text%")
        }
        val total = UsersTable.selectAll().where(condition).count()
        val items = UsersTable.selectAll()
            .where(condition)
            .orderBy(UsersTable.fullName to SortOrder.ASC, UsersTable.id to SortOrder.ASC)
            .limit(page.limit)
            .offset(page.offset)
            .map { it.toUser() }
        return Page(items, total, page.limit, page.offset)
    }

    override fun findActive(departmentIds: Collection<Long>?): List<User> {
        if (departmentIds != null && departmentIds.isEmpty()) return emptyList()
        val active = UsersTable.status eq UserStatus.ACTIVE
        val condition = if (departmentIds == null) active else active and (UsersTable.departmentId inList departmentIds)
        return UsersTable.selectAll().where(condition).orderBy(UsersTable.id).map { it.toUser() }
    }

    override fun countActiveAdmins(): Long = UsersTable.selectAll()
        .where { (UsersTable.role eq Role.ADMIN) and (UsersTable.status eq UserStatus.ACTIVE) }
        .count()

    override fun create(user: NewUser, passwordHash: String, createdAt: Instant): User {
        val id = onUniqueViolation("uq_users__email", { conflict("EMAIL_TAKEN", "Адрес ${user.email} уже занят") }) {
            UsersTable.insert {
                it[UsersTable.email] = user.email
                it[UsersTable.fullName] = user.fullName
                it[UsersTable.position] = user.position
                it[UsersTable.departmentId] = user.departmentId
                it[UsersTable.role] = user.role
                it[UsersTable.status] = UserStatus.ACTIVE
                it[UsersTable.passwordHash] = passwordHash
                it[UsersTable.createdAt] = createdAt.toDbTime()
            }[UsersTable.id]
        }
        return User(
            id,
            user.email,
            user.fullName,
            user.position,
            user.departmentId,
            user.role,
            UserStatus.ACTIVE,
            createdAt,
        )
    }

    override fun update(user: User) {
        UsersTable.update({ UsersTable.id eq user.id }) {
            it[UsersTable.fullName] = user.fullName
            it[UsersTable.position] = user.position
            it[UsersTable.departmentId] = user.departmentId
            it[UsersTable.role] = user.role
            it[UsersTable.status] = user.status
        }
    }

    private fun ResultRow.toUser() = User(
        id = this[UsersTable.id],
        email = this[UsersTable.email],
        fullName = this[UsersTable.fullName],
        position = this[UsersTable.position],
        departmentId = this[UsersTable.departmentId],
        role = this[UsersTable.role],
        status = this[UsersTable.status],
        createdAt = this[UsersTable.createdAt].toInstant(),
    )
}
