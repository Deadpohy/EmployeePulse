package ru.otklik.server.identity.service

import ru.otklik.server.common.Role

data class CreateUserCommand(
    val email: String,
    val fullName: String,
    val position: String?,
    val departmentId: Long?,
    val role: Role,
    val password: String,
)
