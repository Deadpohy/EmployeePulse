package ru.otklik.server.identity.service

import ru.otklik.server.common.TransactionRunner

class UserDirectory(
    private val tx: TransactionRunner,
    private val users: UserRepository,
    private val departments: DepartmentRepository,
) {
    fun findById(id: Long): User? = tx.inTransaction { users.findById(id) }

    fun findByIds(ids: Collection<Long>): List<User> =
        if (ids.isEmpty()) emptyList() else tx.inTransaction { users.findByIds(ids.toSet()) }

    fun findByEmails(emails: Collection<String>): List<User> =
        if (emails.isEmpty()) emptyList() else tx.inTransaction { users.findByEmails(emails.toSet()) }

    fun activeUsers(departmentIds: Collection<Long>?): List<User> =
        tx.inTransaction { users.findActive(departmentIds?.toSet()) }

    fun departmentTree(): DepartmentTree = DepartmentTree(tx.inTransaction { departments.findAll() })
}
