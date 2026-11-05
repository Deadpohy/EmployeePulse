package ru.otklik.server.identity.infra

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.JWTVerificationException
import ru.otklik.server.common.SecuritySettings
import ru.otklik.server.identity.service.IssuedToken
import ru.otklik.server.identity.service.TokenService
import java.time.Clock
import java.util.Date

class JwtTokenService(
    private val settings: SecuritySettings,
    private val clock: Clock,
) : TokenService {
    private val algorithm = Algorithm.HMAC256(settings.jwtSecret)

    private val verifier: JWTVerifier = (
        JWT.require(algorithm)
            .withIssuer(settings.jwtIssuer)
            .withAudience(settings.jwtAudience) as JWTVerifier.BaseVerification
        ).build(clock)

    override fun issue(userId: Long): IssuedToken {
        val now = clock.instant()
        val expiresAt = now.plus(settings.tokenTtl)
        val token = JWT.create()
            .withIssuer(settings.jwtIssuer)
            .withAudience(settings.jwtAudience)
            .withSubject(userId.toString())
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(expiresAt))
            .sign(algorithm)
        return IssuedToken(token, expiresAt)
    }

    override fun verify(token: String): Long? =
        try {
            verifier.verify(token).subject?.toLongOrNull()
        } catch (e: JWTVerificationException) {
            null
        }
}
