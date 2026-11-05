package ru.otklik.server.identity.infra

import ru.otklik.server.identity.service.PasswordHasher
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class Pbkdf2PasswordHasher(private val iterations: Int) : PasswordHasher {
    private val random = SecureRandom()
    private val encoder = Base64.getEncoder().withoutPadding()
    private val decoder = Base64.getDecoder()

    override fun hash(password: String): String {
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        val hash = derive(password, salt, iterations)
        return listOf(ALGORITHM, iterations.toString(), encoder.encodeToString(salt), encoder.encodeToString(hash))
            .joinToString(SEPARATOR)
    }

    override fun matches(password: String, encodedHash: String): Boolean {
        val parts = encodedHash.split(SEPARATOR)
        if (parts.size != 4 || parts[0] != ALGORITHM) return false
        val storedIterations = parts[1].toIntOrNull() ?: return false
        val salt = runCatching { decoder.decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { decoder.decode(parts[3]) }.getOrNull() ?: return false
        return MessageDigest.isEqual(derive(password, salt, storedIterations), expected)
    }

    private fun derive(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private companion object {
        const val ALGORITHM = "pbkdf2_sha256"
        const val SEPARATOR = "$"
        const val SALT_BYTES = 16
        const val KEY_BITS = 256
    }
}
