package ru.otklik.server.common

import java.time.Duration

data class SecuritySettings(
    val jwtSecret: String,
    val jwtIssuer: String,
    val jwtAudience: String,
    val tokenTtl: Duration,
    val passwordHashIterations: Int,
) {
    init {
        require(jwtSecret.length >= 32) { "JWT_SECRET должен быть не короче 32 символов" }
        require(passwordHashIterations >= 1_000) { "PASSWORD_HASH_ITERATIONS должен быть не меньше 1000" }
    }

    override fun toString() =
        "SecuritySettings(jwtSecret=***, jwtIssuer=$jwtIssuer, jwtAudience=$jwtAudience, tokenTtl=$tokenTtl)"
}
