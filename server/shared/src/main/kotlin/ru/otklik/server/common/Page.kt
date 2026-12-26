package ru.otklik.server.common

data class Page<T>(val items: List<T>, val total: Long, val limit: Int, val offset: Long) {
    fun <R> map(transform: (T) -> R): Page<R> = Page(items.map(transform), total, limit, offset)
}
