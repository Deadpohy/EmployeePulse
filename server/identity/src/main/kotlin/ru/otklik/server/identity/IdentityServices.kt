package ru.otklik.server.identity

import ru.otklik.server.common.AppConfig
import ru.otklik.server.common.TransactionRunner
import ru.otklik.server.identity.infra.ExposedDepartmentRepository
import ru.otklik.server.identity.infra.ExposedUserRepository
import ru.otklik.server.identity.infra.JwtTokenService
import ru.otklik.server.identity.infra.Pbkdf2PasswordHasher
import ru.otklik.server.identity.service.AuthService
import ru.otklik.server.identity.service.BootstrapService
import ru.otklik.server.identity.service.LocalUserDirectory
import ru.otklik.server.identity.service.OrgAdminService
import java.time.Clock

class IdentityServices(config: AppConfig, tx: TransactionRunner, clock: Clock) {
    private val users = ExposedUserRepository()
    private val departments = ExposedDepartmentRepository()
    private val passwordHasher = Pbkdf2PasswordHasher(config.security.passwordHashIterations)

    val auth = AuthService(tx, users, passwordHasher, JwtTokenService(config.security, clock))
    val directory = LocalUserDirectory(tx, users, departments)
    val org = OrgAdminService(tx, users, departments, passwordHasher, config.company.mailDomain, clock)
    val bootstrap = BootstrapService(tx, users, departments, passwordHasher, config.company.mailDomain, clock)
}
