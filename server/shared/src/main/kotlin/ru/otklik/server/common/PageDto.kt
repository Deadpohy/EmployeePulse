package ru.otklik.server.common

import kotlinx.serialization.Serializable

@Serializable
data class PageDto<T>(val items: List<T>, val total: Long, val limit: Int, val offset: Long)
