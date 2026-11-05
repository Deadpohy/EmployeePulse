package ru.otklik.server.identity.service

import org.slf4j.LoggerFactory
import ru.otklik.server.common.Actor
import ru.otklik.server.common.Emails
import ru.otklik.server.common.TransactionRunner
import ru.otklik.server.common.forbidden
import ru.otklik.server.common.unauthorized
import ru.otklik.server.common.validate

data class LoginResult(val token: IssuedToken, val user: User)

class AuthService(
    private val tx: TransactionRunner,
    private val users: UserRepository,
    private val hasher: PasswordHasher,
    private val tokens: TokenService,
) {
    private val log = LoggerFactory.getLogger(AuthService::class.java)

    private val timingDummyHash by lazy { hasher.hash("timing-protection-dummy-password") }

    fun login(email: String, password: String): LoginResult {
        validate {
            text(email, "email", max = 254)
            text(password, "password", max = 128)
        }
        val credentials = tx.inTransaction { users.findCredentials(Emails.normalize(email)) }

        if (credentials == null) {
            hasher.matches(password, timingDummyHash)
            log.info("Неудачный вход: адрес не найден")
            throw invalidCredentials()
        }
        if (!hasher.matches(password, credentials.passwordHash)) {
            log.info("Неудачный вход: неверный пароль, пользователь id={}", credentials.user.id)
            throw invalidCredentials()
        }
        if (!credentials.user.isActive) {
            log.info("Отказ во входе: пользователь id={} заблокирован", credentials.user.id)
            throw forbidden("USER_BLOCKED", "Учётная запись заблокирована")
        }

        val token = tokens.issue(credentials.user.id)
        log.info("Вход выполнен: пользователь id={}", credentials.user.id)
        return LoginResult(token, credentials.user)
    }

    fun authenticate(token: String): Actor? {
        val userId = tokens.verify(token) ?: return null
        val user = tx.inTransaction { users.findById(userId) } ?: return null
        return if (user.isActive) Actor(user.id, user.role) else null
    }

    private fun invalidCredentials() = unauthorized("INVALID_CREDENTIALS", "Неверный email или пароль")
}
