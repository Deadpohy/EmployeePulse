package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class Person(val name: String, val email: String? = null)
