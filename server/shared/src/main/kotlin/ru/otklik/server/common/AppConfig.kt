package ru.otklik.server.common

import io.ktor.server.config.ApplicationConfig
import java.time.Duration

data class AppConfig(
    val database: DatabaseSettings,
    val security: SecuritySettings,
    val company: CompanySettings,
    val bootstrap: BootstrapSettings,
    val jobs: JobSettings,
) {
    companion object {
        fun load(config: ApplicationConfig): AppConfig {
            fun string(path: String): String = config.property(path).getString()
            fun optional(path: String): String? = config.propertyOrNull(path)?.getString()?.takeIf { it.isNotBlank() }
            fun int(path: String): Int = string(path).toIntOrNull()
                ?: error("Параметр $path должен быть целым числом, сейчас: ${string(path)}")
            fun boolean(path: String): Boolean = string(path).toBooleanStrictOrNull()
                ?: error("Параметр $path должен быть true или false, сейчас: ${string(path)}")

            return AppConfig(
                database = config.databaseSettings(),
                security = SecuritySettings(
                    jwtSecret = string("security.jwtSecret"),
                    jwtIssuer = string("security.jwtIssuer"),
                    jwtAudience = string("security.jwtAudience"),
                    tokenTtl = Duration.ofMinutes(int("security.tokenTtlMinutes").toLong()),
                    passwordHashIterations = int("security.passwordHashIterations"),
                ),
                company = CompanySettings(
                    mailDomain = string("company.mailDomain").lowercase(),
                ),
                bootstrap = BootstrapSettings(
                    adminEmail = optional("bootstrap.adminEmail"),
                    adminPassword = optional("bootstrap.adminPassword"),
                    seedDemoData = boolean("bootstrap.seedDemoData"),
                    demoPassword = optional("bootstrap.demoPassword"),
                ),
                jobs = config.jobSettings(),
            )
        }
    }
}
