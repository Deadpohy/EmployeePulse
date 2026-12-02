package ru.otklik.server.mail

import ru.otklik.server.common.DatabaseFactory
import ru.otklik.server.common.ExposedTransactionRunner
import ru.otklik.server.mail.infra.ExposedMailRepository
import ru.otklik.server.mail.infra.NotificationInbox
import ru.otklik.server.mail.service.SystemMailer
import ru.otklik.server.support.IntegrationTest
import ru.otklik.server.support.TestDatabase
import ru.otklik.server.surveys.infra.NotificationOutbox
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationRecoveryTest : IntegrationTest() {
    @Test
    fun `unacknowledged publish is retried and duplicate delivery is harmless`() = withApp {
        DatabaseFactory.connect(TestDatabase.settings()).use { db ->
            val tx = ExposedTransactionRunner(db.database)
            val outbox = NotificationOutbox(tx)
            val inbox = NotificationInbox(tx, SystemMailer(tx, ExposedMailRepository(), clock))
            val recipient = userId("dev1")
            tx.inTransaction {
                outbox.send(listOf(recipient), "Приглашение", "Ответьте на опрос", "otklik://surveys/1")
            }

            assertFailsWith<IllegalStateException> {
                outbox.publishNext { _, _ -> error("Нет подтверждения от Kafka") }
            }
            var event: Pair<Long, String>? = null
            assertTrue(outbox.publishNext { id, payload -> event = id to payload })
            val (id, payload) = requireNotNull(event)
            inbox.deliver(id, payload)
            inbox.deliver(id, payload)
            assertFalse(outbox.publishNext { _, _ -> error("Очередь уже пуста") })
            assertEquals(
                1L,
                TestDatabase.queryLong("SELECT count(*) FROM mailbox_entries WHERE owner_id = ?", recipient),
            )
        }
    }
}
