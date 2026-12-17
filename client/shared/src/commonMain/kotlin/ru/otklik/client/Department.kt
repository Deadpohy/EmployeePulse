package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class Department(val id: Long, val name: String)
