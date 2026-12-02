package ru.otklik.server.support

import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeEach
import ru.otklik.server.Services
import ru.otklik.server.common.Actor
import ru.otklik.server.common.AppConfig
import ru.otklik.server.common.BootstrapSettings
import ru.otklik.server.common.CompanySettings
import ru.otklik.server.common.JobSettings
import ru.otklik.server.common.SecuritySettings
import ru.otklik.server.configureApp
import java.time.Duration
import java.time.Instant

abstract class IntegrationTest {
    protected val clock = MutableClock(Instant.parse("2026-10-21T09:00:00Z"))

    @BeforeEach
    fun prepareDatabase() {
        assumeTrue(TestDatabase.dockerAvailable, "Docker недоступен, интеграционные тесты пропущены")
        TestDatabase.reset()
    }

    protected fun testConfig() = AppConfig(
        database = TestDatabase.settings(),
        security = SecuritySettings(
            jwtSecret = "integration-test-secret-integration-test",
            jwtIssuer = "otklik",
            jwtAudience = "otklik-api",
            tokenTtl = Duration.ofDays(60),
            passwordHashIterations = 1_000,
        ),
        company = CompanySettings(mailDomain = DOMAIN),
        bootstrap = BootstrapSettings(
            adminEmail = ADMIN_EMAIL,
            adminPassword = ADMIN_PASSWORD,
            seedDemoData = true,
            demoPassword = DEMO_PASSWORD,
        ),
        jobs = JobSettings(enabled = false, interval = Duration.ofMinutes(1)),
    )

    protected fun withApp(block: suspend AppContext.() -> Unit) = testApplication {
        environment { config = MapApplicationConfig() }
        lateinit var services: Services
        application {
            services = configureApp(testConfig(), clock)
        }
        startApplication()
        AppContext(Api(client), services).block()
    }

    companion object {
        const val DOMAIN = "otklik.local"
        const val ADMIN_EMAIL = "admin@otklik.local"
        const val ADMIN_PASSWORD = "admin-password"
        const val DEMO_PASSWORD = "demo-password"

        fun email(login: String) = "$login@$DOMAIN"
    }
}

class AppContext(val api: Api, val services: Services) {
    fun actor(login: String): Actor {
        val user = services.directory.findByEmails(listOf(IntegrationTest.email(login))).single()
        return Actor(user.id, user.role)
    }

    fun userId(login: String): Long = actor(login).userId
}
