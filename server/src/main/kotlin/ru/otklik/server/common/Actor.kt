package ru.otklik.server.common

enum class Role { EMPLOYEE, HR, ADMIN }

data class Actor(val userId: Long, val role: Role)
