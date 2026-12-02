package ru.otklik.server.identity.service

import org.slf4j.LoggerFactory
import ru.otklik.server.common.Emails
import ru.otklik.server.common.Role
import ru.otklik.server.common.TransactionRunner
import java.time.Clock

class BootstrapService(
    private val tx: TransactionRunner,
    private val users: UserRepository,
    private val departments: DepartmentRepository,
    private val hasher: PasswordHasher,
    private val mailDomain: String,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(BootstrapService::class.java)

    fun ensureAdmin(email: String?, password: String?) {
        if (email == null || password == null) {
            if (tx.inTransaction { users.countActiveAdmins() } == 0L) {
                log.warn(
                    "В системе нет администратора. Задайте ADMIN_EMAIL и ADMIN_PASSWORD, чтобы создать его при старте",
                )
            }
            return
        }
        val normalized = Emails.normalize(email)
        require(Emails.isValid(normalized) && Emails.domainOf(normalized) == mailDomain) {
            "ADMIN_EMAIL должен быть адресом в домене @$mailDomain"
        }
        require(password.length >= 8) { "ADMIN_PASSWORD должен быть не короче 8 символов" }

        val created = tx.inTransaction {
            if (users.countActiveAdmins() > 0 || users.findByEmail(normalized) != null) {
                return@inTransaction false
            }
            users.create(
                NewUser(normalized, "Администратор", null, null, Role.ADMIN),
                hasher.hash(password),
                clock.instant(),
            )
            true
        }
        if (created) log.info("Создан администратор {}", normalized)
    }

    fun seedDemoData(password: String) {
        require(password.length >= 8) { "DEMO_PASSWORD должен быть не короче 8 символов" }
        val passwordHash = hasher.hash(password)

        val createdUsers = tx.inTransaction {
            if (departments.findAll().isNotEmpty()) return@inTransaction 0
            val now = clock.instant()
            var count = 0

            fun user(
                login: String,
                name: String,
                position: String,
                department: Department,
                role: Role = Role.EMPLOYEE,
            ): User {
                count++
                return users.create(
                    NewUser("$login@$mailDomain", name, position, department.id, role),
                    passwordHash,
                    now,
                )
            }

            val company = departments.create("Отклик", null, now)
            val development = departments.create("Разработка", company.id, now)
            val backend = departments.create("Бэкенд", development.id, now)
            val sales = departments.create("Продажи", company.id, now)
            val hr = departments.create("HR", company.id, now)

            user("hr", "Анна Смирнова", "HR-бизнес-партнёр", hr, Role.HR)

            val devLead = user("dev.lead", "Игорь Петров", "Руководитель разработки", development)
            user("dev1", "Мария Иванова", "Android-разработчик", development)
            user("dev2", "Дмитрий Соколов", "Android-разработчик", development)
            user("dev3", "Елена Попова", "Дизайнер", development)
            user("dev4", "Артём Волков", "Тестировщик", development)
            user("dev5", "Ксения Морозова", "Аналитик", development)
            user("backend1", "Павел Новиков", "Бэкенд-разработчик", backend)
            user("backend2", "Сергей Фёдоров", "Бэкенд-разработчик", backend)

            val salesLead = user("sales.lead", "Ольга Кузнецова", "Руководитель продаж", sales)
            user("sales1", "Никита Лебедев", "Менеджер по продажам", sales)
            user("sales2", "Алина Козлова", "Менеджер по продажам", sales)

            departments.update(development.copy(headId = devLead.id))
            departments.update(sales.copy(headId = salesLead.id))
            count
        }
        if (createdUsers > 0) {
            log.info("Созданы демо-данные: 5 отделов, {} сотрудников с паролем из DEMO_PASSWORD", createdUsers)
        }
    }
}
