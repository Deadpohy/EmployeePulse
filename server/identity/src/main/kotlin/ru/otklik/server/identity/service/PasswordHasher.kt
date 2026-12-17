package ru.otklik.server.identity.service

interface PasswordHasher {
    fun hash(password: String): String

    fun matches(password: String, encodedHash: String): Boolean
}
