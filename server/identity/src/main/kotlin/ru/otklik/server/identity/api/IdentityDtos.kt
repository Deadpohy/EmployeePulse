package ru.otklik.server.identity.api

import ru.otklik.server.identity.service.Department
import ru.otklik.server.identity.service.User

fun User.toDto() = UserDto(id, email, fullName, position, departmentId, role, status)

fun Department.toDto() = DepartmentDto(id, name, parentId, headId)
