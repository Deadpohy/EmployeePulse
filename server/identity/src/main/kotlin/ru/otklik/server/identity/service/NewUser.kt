package ru.otklik.server.identity.service

import ru.otklik.server.common.Role

data class NewUser(
    val email: String,
    val fullName: String,
    val position: String?,
    val departmentId: Long?,
    val role: Role,
)
