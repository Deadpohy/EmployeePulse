package ru.otklik.server.identity

import ru.otklik.server.common.SecuritySettings
import ru.otklik.server.identity.infra.JwtTokenService
import ru.otklik.server.support.MutableClock
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class JwtTokenServiceTest {
    private val clock = MutableClock(Instant.parse("2026-10-21T09:00:00Z"))
    private val settings = SecuritySettings(
        jwtSecret = "unit-test-secret-unit-test-secret-0123",
        jwtIssuer = "otklik",
        jwtAudience = "otklik-api",
        tokenTtl = Duration.ofHours(1),
        passwordHashIterations = 1_000,
    )
    private val tokens = JwtTokenService(settings, clock)

    @Test
    fun `issued token resolves to user id`() {
        val token = tokens.issue(42)
        assertEquals(42L, tokens.verify(token.value))
        assertEquals(clock.instant().plus(Duration.ofHours(1)), token.expiresAt)
    }

    @Test
    fun `expired token is rejected`() {
        val token = tokens.issue(42)
        clock.advance(Duration.ofHours(2))
        assertNull(tokens.verify(token.value))
    }

    @Test
    fun `token signed with another secret is rejected`() {
        val foreign = JwtTokenService(settings.copy(jwtSecret = "another-secret-another-secret-0123456"), clock)
        assertNull(tokens.verify(foreign.issue(42).value))
        assertNull(tokens.verify("garbage"))
    }
}
