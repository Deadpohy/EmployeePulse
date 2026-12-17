package ru.otklik.server.identity.service

interface TokenService {
    fun issue(userId: Long): IssuedToken

    fun verify(token: String): Long?
}
