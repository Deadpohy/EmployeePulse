package ru.otklik.server.identity.api

import kotlinx.serialization.Serializable

@Serializable
data class MeResponse(val user: UserDto, val managedDepartmentIds: List<Long>)
