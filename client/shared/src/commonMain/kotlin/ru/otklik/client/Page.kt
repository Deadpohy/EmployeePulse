package ru.otklik.client

import kotlinx.serialization.Serializable

@Serializable
data class Page<T>(val items: List<T>, val total: Long)
