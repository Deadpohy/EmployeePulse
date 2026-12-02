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

data class DatabaseSettings(val url: String, val user: String, val password: String, val maxPoolSize: Int) {
    override fun toString() = "DatabaseSettings(url=$url, user=$user, password=***, maxPoolSize=$maxPoolSize)"
}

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

data class CompanySettings(val mailDomain: String)

data class BootstrapSettings(
    val adminEmail: String?,
    val adminPassword: String?,
    val seedDemoData: Boolean,
    val demoPassword: String?,
) {
    override fun toString() =
        "BootstrapSettings(adminEmail=$adminEmail, adminPassword=***, seedDemoData=$seedDemoData, demoPassword=***)"
}

data class JobSettings(val enabled: Boolean, val interval: Duration)

fun ApplicationConfig.databaseSettings() = DatabaseSettings(
    property("database.url").getString(),
    property("database.user").getString(),
    property("database.password").getString(),
    property("database.maxPoolSize").getString().toInt(),
)

fun ApplicationConfig.jobSettings() = JobSettings(
    property("jobs.enabled").getString().toBooleanStrict(),
    Duration.ofSeconds(property("jobs.intervalSeconds").getString().toLong()).also { require(it > Duration.ZERO) },
)
