package ru.otklik.server.identity.api

import kotlinx.serialization.Serializable
import ru.otklik.server.common.Role
import ru.otklik.server.identity.service.Department
import ru.otklik.server.identity.service.User
import ru.otklik.server.identity.service.UserStatus

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class LoginResponse(
    val accessToken: String,
    val tokenType: String,
    val expiresAt: String,
    val user: UserDto,
)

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

@Serializable
data class MeResponse(
    val user: UserDto,
    val managedDepartmentIds: List<Long>,
)

@Serializable
data class DepartmentDto(val id: Long, val name: String, val parentId: Long?, val headId: Long?)

@Serializable
data class CreateDepartmentRequest(val name: String, val parentId: Long? = null)

@Serializable
data class AssignHeadRequest(val userId: Long)

@Serializable
data class CreateUserRequest(
    val email: String,
    val fullName: String,
    val position: String? = null,
    val departmentId: Long? = null,
    val role: Role = Role.EMPLOYEE,
    val password: String,
)

@Serializable
data class UpdateUserRequest(
    val fullName: String? = null,
    val position: String? = null,
    val departmentId: Long? = null,
    val role: Role? = null,
    val status: UserStatus? = null,
)

fun User.toDto() = UserDto(id, email, fullName, position, departmentId, role, status)

fun Department.toDto() = DepartmentDto(id, name, parentId, headId)
