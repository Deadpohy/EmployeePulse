package ru.otklik.server.mail.service

import org.slf4j.LoggerFactory
import ru.otklik.server.common.PeriodicJob

class TrashCleanupJob(private val mailService: MailService) : PeriodicJob {
    private val log = LoggerFactory.getLogger(TrashCleanupJob::class.java)

    override val name = "mail-trash-cleanup"

    override fun run() {
        val removed = mailService.purgeExpiredTrash()
        if (removed > 0) log.info("Очистка корзин: удалено записей {}", removed)
    }
}
