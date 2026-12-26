package ru.otklik.server.identity.service

data class LoginResult(val token: IssuedToken, val user: User)
