package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class User(val id: Long, val email: String, val fullName: String, val role: String)
