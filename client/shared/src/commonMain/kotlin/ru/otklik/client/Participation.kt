package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class Participation(val invited: Int, val responded: Int)
