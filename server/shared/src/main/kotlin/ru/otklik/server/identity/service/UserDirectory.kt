package ru.otklik.server.identity.service

interface UserDirectory {
    fun findById(id: Long): User? = findByIds(listOf(id)).singleOrNull()
    fun findByIds(ids: Collection<Long>): List<User>
    fun findByEmails(emails: Collection<String>): List<User>
    fun activeUsers(departmentIds: Collection<Long>?): List<User>
    fun departmentTree(): DepartmentTree
}
