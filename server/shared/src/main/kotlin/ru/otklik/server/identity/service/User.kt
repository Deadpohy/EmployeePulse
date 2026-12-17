package ru.otklik.server.identity.service

import ru.otklik.server.common.Role
import java.time.Instant

data class User(
    val id: Long,
    val email: String,
    val fullName: String,
    val position: String?,
    val departmentId: Long?,
    val role: Role,
    val status: UserStatus,
    val createdAt: Instant,
) {
    val isActive: Boolean get() = status == UserStatus.ACTIVE
}
