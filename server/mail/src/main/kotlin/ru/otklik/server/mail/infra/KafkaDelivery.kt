package ru.otklik.server.mail.infra

import io.ktor.server.application.Application
import kotlinx.coroutines.isActive
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.common.serialization.StringDeserializer
import ru.otklik.server.common.NOTIFICATION_TOPIC
import ru.otklik.server.common.worker
import java.time.Duration

fun Application.consumeNotifications(brokers: String, inbox: NotificationInbox) {
    worker("survey-mail-delivery") {
        val consumer = KafkaConsumer(
            mapOf(
                "bootstrap.servers" to brokers,
                "group.id" to "mail-delivery-v1",
                "enable.auto.commit" to false,
                "auto.offset.reset" to "earliest",
                "max.poll.records" to 1,
            ),
            StringDeserializer(),
            StringDeserializer(),
        )
        try {
            consumer.subscribe(listOf(NOTIFICATION_TOPIC))
            while (isActive) {
                val records = consumer.poll(Duration.ofMillis(300))
                if (!records.isEmpty) {
                    records.forEach { inbox.deliver(it.key().toLong(), it.value()) }
                    consumer.commitSync(Duration.ofSeconds(3))
                }
            }
        } finally {
            consumer.close(Duration.ofSeconds(2))
        }
    }
}
