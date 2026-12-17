package ru.otklik.server.identity.service

import java.time.Instant

interface DepartmentRepository {
    fun findAll(): List<Department>

    fun findById(id: Long): Department?

    fun create(name: String, parentId: Long?, createdAt: Instant): Department

    fun update(department: Department)

    fun clearHead(userId: Long)
}
