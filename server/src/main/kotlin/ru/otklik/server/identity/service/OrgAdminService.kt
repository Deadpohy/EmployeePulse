package ru.otklik.server.identity.service

import org.slf4j.LoggerFactory
import ru.otklik.server.common.Actor
import ru.otklik.server.common.Emails
import ru.otklik.server.common.Page
import ru.otklik.server.common.PageRequest
import ru.otklik.server.common.Role
import ru.otklik.server.common.TransactionRunner
import ru.otklik.server.common.conflict
import ru.otklik.server.common.forbidden
import ru.otklik.server.common.invalidField
import ru.otklik.server.common.notFound
import ru.otklik.server.common.validate
import java.time.Clock

data class CreateUserCommand(
    val email: String,
    val fullName: String,
    val position: String?,
    val departmentId: Long?,
    val role: Role,
    val password: String,
)

data class UpdateUserCommand(
    val fullName: String? = null,
    val position: String? = null,
    val departmentId: Long? = null,
    val role: Role? = null,
    val status: UserStatus? = null,
)

class OrgAdminService(
    private val tx: TransactionRunner,
    private val users: UserRepository,
    private val departments: DepartmentRepository,
    private val hasher: PasswordHasher,
    private val mailDomain: String,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(OrgAdminService::class.java)

    fun listDepartments(): List<Department> = tx.inTransaction { departments.findAll() }.sortedBy { it.id }

    fun searchUsers(query: String?, page: PageRequest): Page<User> = tx.inTransaction { users.search(query, page) }

    fun getUser(id: Long): User = tx.inTransaction { users.findById(id) } ?: throw userNotFound()

    fun createDepartment(actor: Actor, name: String, parentId: Long?): Department {
        requireAdmin(actor)
        validate { text(name, "name", max = 200) }
        val department = tx.inTransaction {
            if (parentId != null && departments.findById(parentId) == null) {
                throw invalidField("parentId", "Отдел не найден")
            }
            departments.create(name.trim(), parentId, clock.instant())
        }
        log.info("Создан отдел id={} «{}»", department.id, department.name)
        return department
    }

    fun assignHead(actor: Actor, departmentId: Long, userId: Long): Department {
        requireAdmin(actor)
        val department = tx.inTransaction {
            val department = departments.findById(departmentId) ?: throw departmentNotFound()
            val user = users.findById(userId) ?: throw invalidField("userId", "Сотрудник не найден")
            if (!user.isActive) {
                throw conflict("USER_BLOCKED", "Заблокированного сотрудника нельзя назначить главой отдела")
            }
            if (user.departmentId != departmentId) {
                throw conflict("HEAD_NOT_IN_DEPARTMENT", "Главой можно назначить только сотрудника этого отдела")
            }
            department.copy(headId = userId).also { departments.update(it) }
        }
        log.info("Отдел id={}: назначен глава, пользователь id={}", departmentId, userId)
        return department
    }

    fun removeHead(actor: Actor, departmentId: Long): Department {
        requireAdmin(actor)
        return tx.inTransaction {
            val department = departments.findById(departmentId) ?: throw departmentNotFound()
            department.copy(headId = null).also { departments.update(it) }
        }
    }

    fun createUser(actor: Actor, command: CreateUserCommand): User {
        requireAdmin(actor)
        val email = Emails.normalize(command.email)
        validate {
            text(command.email, "email", max = 254)
            if (command.email.isNotBlank()) {
                rule(Emails.isValid(email), "email", "Некорректный адрес")
                rule(Emails.domainOf(email) == mailDomain, "email", "Адрес должен быть в домене @$mailDomain")
            }
            text(command.fullName, "fullName", max = 200)
            text(command.position, "position", max = 200, required = false)
            rule(command.password.length in 8..128, "password", "От 8 до 128 символов")
        }
        val passwordHash = hasher.hash(command.password)

        val user = tx.inTransaction {
            command.departmentId?.let {
                if (departments.findById(it) == null) throw invalidField("departmentId", "Отдел не найден")
            }
            if (users.findByEmail(email) != null) {
                throw conflict("EMAIL_TAKEN", "Адрес $email уже занят")
            }
            users.create(
                NewUser(
                    email = email,
                    fullName = command.fullName.trim(),
                    position = command.position?.trim()?.ifEmpty { null },
                    departmentId = command.departmentId,
                    role = command.role,
                ),
                passwordHash,
                clock.instant(),
            )
        }
        log.info("Создан сотрудник id={} с ролью {}", user.id, user.role)
        return user
    }

    fun updateUser(actor: Actor, userId: Long, command: UpdateUserCommand): User {
        requireAdmin(actor)
        validate {
            if (command.fullName != null) text(command.fullName, "fullName", max = 200)
            text(command.position, "position", max = 200, required = false)
        }
        val updated = tx.inTransaction {
            val user = users.findById(userId) ?: throw userNotFound()
            command.departmentId?.let {
                if (departments.findById(it) == null) throw invalidField("departmentId", "Отдел не найден")
            }
            val updated = user.copy(
                fullName = command.fullName?.trim() ?: user.fullName,
                position = if (command.position != null) command.position.trim().ifEmpty { null } else user.position,
                departmentId = command.departmentId ?: user.departmentId,
                role = command.role ?: user.role,
                status = command.status ?: user.status,
            )
            if (actor.userId == userId && (!updated.isActive || updated.role != Role.ADMIN)) {
                throw conflict("CANNOT_DEMOTE_SELF", "Нельзя заблокировать себя или снять с себя роль администратора")
            }
            val wasActiveAdmin = user.role == Role.ADMIN && user.isActive
            val staysActiveAdmin = updated.role == Role.ADMIN && updated.isActive
            if (wasActiveAdmin && !staysActiveAdmin && users.countActiveAdmins() <= 1) {
                throw conflict("LAST_ADMIN", "Нельзя оставить компанию без администратора")
            }
            if (!updated.isActive || updated.departmentId != user.departmentId) {
                departments.clearHead(userId)
            }
            users.update(updated)
            updated
        }
        log.info("Изменён сотрудник id={}: роль {}, статус {}", updated.id, updated.role, updated.status)
        return updated
    }

    private fun requireAdmin(actor: Actor) {
        if (actor.role != Role.ADMIN) throw forbidden("ADMIN_ONLY", "Действие доступно только администратору")
    }

    private fun userNotFound() = notFound("USER_NOT_FOUND", "Сотрудник не найден")

    private fun departmentNotFound() = notFound("DEPARTMENT_NOT_FOUND", "Отдел не найден")
}
