package ru.otklik.server.mail

import ru.otklik.server.common.TransactionRunner
import ru.otklik.server.identity.service.UserDirectory
import ru.otklik.server.mail.infra.ExposedMailRepository
import ru.otklik.server.mail.infra.ExposedMailingListRepository
import ru.otklik.server.mail.service.MailService
import ru.otklik.server.mail.service.MailingListService
import ru.otklik.server.mail.service.SystemMailer
import ru.otklik.server.mail.service.TrashCleanupJob
import java.time.Clock

class MailServices(tx: TransactionRunner, directory: UserDirectory, mailDomain: String, clock: Clock) {
    private val messages = ExposedMailRepository()
    private val mailingListRepository = ExposedMailingListRepository()

    val mail = MailService(tx, messages, mailingListRepository, directory, clock)
    val mailingLists = MailingListService(tx, mailingListRepository, directory, mailDomain, clock)
    val systemMailer = SystemMailer(tx, messages, clock)
    val trashCleanup = TrashCleanupJob(mail)
}
