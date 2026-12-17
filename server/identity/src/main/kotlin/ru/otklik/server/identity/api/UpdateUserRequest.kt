package ru.otklik.server.identity.api

import kotlinx.serialization.Serializable
import ru.otklik.server.common.Role
import ru.otklik.server.identity.service.UserStatus

@Serializable
data class UpdateUserRequest(
    val fullName: String? = null,
    val position: String? = null,
    val departmentId: Long? = null,
    val role: Role? = null,
    val status: UserStatus? = null,
)
