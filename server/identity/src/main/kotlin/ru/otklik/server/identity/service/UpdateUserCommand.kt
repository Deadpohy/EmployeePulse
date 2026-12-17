package ru.otklik.server.identity.service

import ru.otklik.server.common.Role

data class UpdateUserCommand(
    val fullName: String? = null,
    val position: String? = null,
    val departmentId: Long? = null,
    val role: Role? = null,
    val status: UserStatus? = null,
)
