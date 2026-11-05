package ru.otklik.server.common

object Emails {
    private val pattern = Regex("^[a-z0-9._%+-]+@[a-z0-9-]+(\\.[a-z0-9-]+)*\\.[a-z]{2,}$")

    fun normalize(raw: String): String = raw.trim().lowercase()

    fun isValid(normalized: String): Boolean = pattern.matches(normalized)

    fun domainOf(normalized: String): String = normalized.substringAfter('@')
}
