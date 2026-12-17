package ru.otklik.server.identity.service

data class UserCredentials(val user: User, val passwordHash: String)
