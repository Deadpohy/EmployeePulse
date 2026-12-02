package ru.otklik.server.identity.service

import ru.otklik.server.common.TransactionRunner

class LocalUserDirectory(
    private val tx: TransactionRunner,
    private val users: UserRepository,
    private val departments: DepartmentRepository,
) : UserDirectory {
    override fun findById(id: Long): User? = tx.inTransaction { users.findById(id) }

    override fun findByIds(ids: Collection<Long>): List<User> =
        if (ids.isEmpty()) emptyList() else tx.inTransaction { users.findByIds(ids.toSet()) }

    override fun findByEmails(emails: Collection<String>): List<User> =
        if (emails.isEmpty()) emptyList() else tx.inTransaction { users.findByEmails(emails.toSet()) }

    override fun activeUsers(departmentIds: Collection<Long>?): List<User> =
        tx.inTransaction { users.findActive(departmentIds?.toSet()) }

    override fun departmentTree(): DepartmentTree = DepartmentTree(tx.inTransaction { departments.findAll() })
}
