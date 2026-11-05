package ru.otklik.server.identity.infra

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import ru.otklik.server.common.Role
import ru.otklik.server.identity.service.UserStatus

object DepartmentsTable : Table("departments") {
    val id = long("id").autoIncrement()
    val name = varchar("name", 200)
    val parentId = long("parent_id").nullable()
    val headId = long("head_id").nullable()
    val createdAt = timestampWithTimeZone("created_at")

    override val primaryKey = PrimaryKey(id)
}

object UsersTable : Table("users") {
    val id = long("id").autoIncrement()
    val email = varchar("email", 254)
    val fullName = varchar("full_name", 200)
    val position = varchar("position", 200).nullable()
    val departmentId = long("department_id").nullable()
    val role = enumerationByName<Role>("role", 16)
    val status = enumerationByName<UserStatus>("status", 16)
    val passwordHash = varchar("password_hash", 255)
    val createdAt = timestampWithTimeZone("created_at")

    override val primaryKey = PrimaryKey(id)
}
