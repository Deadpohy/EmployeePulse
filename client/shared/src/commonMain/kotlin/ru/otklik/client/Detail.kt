package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
internal data class Detail(val field: String, val message: String)
