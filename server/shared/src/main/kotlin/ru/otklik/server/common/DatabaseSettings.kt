package ru.otklik.server.common

data class DatabaseSettings(val url: String, val user: String, val password: String, val maxPoolSize: Int) {
    override fun toString() = "DatabaseSettings(url=$url, user=$user, password=***, maxPoolSize=$maxPoolSize)"
}
