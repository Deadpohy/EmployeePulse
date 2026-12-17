package ru.otklik.server.identity.api

import kotlinx.serialization.Serializable

@Serializable
data class CreateDepartmentRequest(val name: String, val parentId: Long? = null)
