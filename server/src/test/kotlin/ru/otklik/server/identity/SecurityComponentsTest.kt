package ru.otklik.server.identity

import ru.otklik.server.common.SecuritySettings
import ru.otklik.server.identity.infra.JwtTokenService
import ru.otklik.server.identity.infra.Pbkdf2PasswordHasher
import ru.otklik.server.support.MutableClock
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Pbkdf2PasswordHasherTest {
    private val hasher = Pbkdf2PasswordHasher(iterations = 1_000)

    @Test
    fun `correct password matches its hash`() {
        val hash = hasher.hash("correct horse battery staple")
        assertTrue(hasher.matches("correct horse battery staple", hash))
        assertFalse(hasher.matches("wrong password", hash))
    }

    @Test
    fun `same password gives different hashes because of salt`() {
        assertNotEquals(hasher.hash("password123"), hasher.hash("password123"))
    }

    @Test
    fun `hash made with other iteration count is still verified`() {
        val oldHash = Pbkdf2PasswordHasher(iterations = 2_000).hash("password123")
        assertTrue(hasher.matches("password123", oldHash))
    }

    @Test
    fun `malformed hash never matches`() {
        assertFalse(hasher.matches("password123", "not-a-hash"))
        assertFalse(hasher.matches("password123", "pbkdf2_sha256\$abc\$!!!\$!!!"))
    }
}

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
