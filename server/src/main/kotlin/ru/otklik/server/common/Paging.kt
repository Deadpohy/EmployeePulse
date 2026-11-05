package ru.otklik.server.common

data class PageRequest(val limit: Int = DEFAULT_LIMIT, val offset: Long = 0) {
    init {
        validate {
            rule(limit in 1..MAX_LIMIT, "limit", "От 1 до $MAX_LIMIT")
            rule(offset >= 0, "offset", "Не меньше 0")
        }
    }

    companion object {
        const val DEFAULT_LIMIT = 20
        const val MAX_LIMIT = 100
    }
}

data class Page<T>(val items: List<T>, val total: Long, val limit: Int, val offset: Long) {
    fun <R> map(transform: (T) -> R): Page<R> = Page(items.map(transform), total, limit, offset)
}
