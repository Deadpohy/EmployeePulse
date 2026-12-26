package ru.otklik.server.surveys.infra

import io.ktor.server.application.Application
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.common.serialization.StringSerializer
import ru.otklik.server.common.NOTIFICATION_TOPIC
import ru.otklik.server.common.worker
import java.time.Duration
import java.util.concurrent.TimeUnit

fun Application.publishNotifications(brokers: String, outbox: NotificationOutbox) {
    worker("survey-mail-publisher") {
        val producer = KafkaProducer(
            mapOf(
                "bootstrap.servers" to brokers,
                "acks" to "all",
                "enable.idempotence" to true,
                "request.timeout.ms" to 2500,
                "delivery.timeout.ms" to 5000,
                "max.block.ms" to 3000,
            ),
            StringSerializer(),
            StringSerializer(),
        )
        try {
            while (isActive) {
                val sent = outbox.publishNext { id, payload ->
                    producer.send(ProducerRecord(NOTIFICATION_TOPIC, id.toString(), payload)).get(6, TimeUnit.SECONDS)
                }
                if (!sent) delay(250)
            }
        } finally {
            producer.close(Duration.ofSeconds(2))
        }
    }
}
