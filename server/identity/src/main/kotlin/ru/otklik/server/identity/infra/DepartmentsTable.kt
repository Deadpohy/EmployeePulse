package ru.otklik.server.identity.infra

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

object DepartmentsTable : Table("departments") {
    val id = long("id").autoIncrement()
    val name = varchar("name", 200)
    val parentId = long("parent_id").nullable()
    val headId = long("head_id").nullable()
    val createdAt = timestampWithTimeZone("created_at")

    override val primaryKey = PrimaryKey(id)
}
