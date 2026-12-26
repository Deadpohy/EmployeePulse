package ru.otklik.server.mail.service

data class KnownMailbox(val userId: Long, val email: String, val active: Boolean)
