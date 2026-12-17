package ru.otklik.server.identity.service

import java.time.Instant

data class IssuedToken(val value: String, val expiresAt: Instant)
