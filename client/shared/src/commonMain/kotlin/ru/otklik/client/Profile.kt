package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class Profile(val user: User, val managedDepartmentIds: List<Long>) {
    val canManage get() = user.role == "HR" || user.role == "EMPLOYEE" && managedDepartmentIds.isNotEmpty()
}
