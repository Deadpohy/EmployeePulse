package ru.otklik.server.identity.infra

import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import ru.otklik.server.common.conflict
import ru.otklik.server.common.onUniqueViolation
import ru.otklik.server.common.toDbTime
import ru.otklik.server.identity.service.Department
import ru.otklik.server.identity.service.DepartmentRepository
import java.time.Instant

class ExposedDepartmentRepository : DepartmentRepository {
    override fun findAll(): List<Department> = DepartmentsTable.selectAll().map { it.toDepartment() }

    override fun findById(id: Long): Department? =
        DepartmentsTable.selectAll().where { DepartmentsTable.id eq id }.singleOrNull()?.toDepartment()

    override fun create(name: String, parentId: Long?, createdAt: Instant): Department {
        val id = onUniqueViolation(
            "uq_departments__parent_id_name",
            { conflict("DEPARTMENT_EXISTS", "Отдел «$name» уже есть на этом уровне") },
        ) {
            DepartmentsTable.insert {
                it[DepartmentsTable.name] = name
                it[DepartmentsTable.parentId] = parentId
                it[DepartmentsTable.createdAt] = createdAt.toDbTime()
            }[DepartmentsTable.id]
        }
        return Department(id, name, parentId, headId = null)
    }

    override fun update(department: Department) {
        DepartmentsTable.update({ DepartmentsTable.id eq department.id }) {
            it[DepartmentsTable.name] = department.name
            it[DepartmentsTable.headId] = department.headId
        }
    }

    override fun clearHead(userId: Long) {
        DepartmentsTable.update({ DepartmentsTable.headId eq userId }) {
            it[DepartmentsTable.headId] = null
        }
    }

    private fun ResultRow.toDepartment() = Department(
        id = this[DepartmentsTable.id],
        name = this[DepartmentsTable.name],
        parentId = this[DepartmentsTable.parentId],
        headId = this[DepartmentsTable.headId],
    )
}
