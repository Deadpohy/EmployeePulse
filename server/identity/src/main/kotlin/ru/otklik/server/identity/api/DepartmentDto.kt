package ru.otklik.server.identity.api

import kotlinx.serialization.Serializable

@Serializable
data class DepartmentDto(val id: Long, val name: String, val parentId: Long?, val headId: Long?)
