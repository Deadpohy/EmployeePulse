package ru.otklik.server.identity.api

import kotlinx.serialization.Serializable
import ru.otklik.server.common.Role

@Serializable
data class CreateUserRequest(
    val email: String,
    val fullName: String,
    val position: String? = null,
    val departmentId: Long? = null,
    val role: Role = Role.EMPLOYEE,
    val password: String,
)
