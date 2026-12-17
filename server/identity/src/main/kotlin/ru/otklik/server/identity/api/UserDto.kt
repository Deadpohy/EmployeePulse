package ru.otklik.server.identity.api

import kotlinx.serialization.Serializable
import ru.otklik.server.common.Role
import ru.otklik.server.identity.service.UserStatus

@Serializable
data class UserDto(
    val id: Long,
    val email: String,
    val fullName: String,
    val position: String?,
    val departmentId: Long?,
    val role: Role,
    val status: UserStatus,
)
