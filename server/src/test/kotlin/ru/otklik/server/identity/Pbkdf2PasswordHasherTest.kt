package ru.otklik.server.identity

import ru.otklik.server.identity.infra.Pbkdf2PasswordHasher
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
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
